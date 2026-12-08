# SPDX-License-Identifier: GPL-3.0-or-later
"""Daily report for JT (in Dutch): what changed, open feedback, downloads per test version.

Runs in GitHub Actions (.github/workflows/dagrapport.yml) with the built-in GITHUB_TOKEN.
Only reads the repo, except: it posts one comment per day on the issue "Dagrapport Volume100"
(label `dagrapport`) and keeps the previous download counts in a hidden note in that issue's text.
No data leaves GitHub.
"""
import datetime as dt
import json
import os
import re
import sys
import urllib.error
import urllib.request
from zoneinfo import ZoneInfo

REPO = os.environ["GITHUB_REPOSITORY"]
TOKEN = os.environ["GITHUB_TOKEN"]
OWNER = "JoranTibor"
AMS = ZoneInfo("Europe/Amsterdam")
LABEL = "dagrapport"
TITLE = "Dagrapport Volume100"
STATE_RE = re.compile(r"<!-- stand: (\{.*?\}) -->", re.S)
now = dt.datetime.now(dt.timezone.utc).replace(microsecond=0)


DRYRUN = os.environ.get("DRYRUN") == "1"  # local test: read only, write nothing


def api(path, method="GET", body=None):
    if DRYRUN and method != "GET":
        print(f"[dry run] {method} {path}")
        return None
    url = path if path.startswith("https://") else f"https://api.github.com/{path}"
    req = urllib.request.Request(url, method=method, data=json.dumps(body).encode() if body is not None else None,
                                 headers={"Authorization": f"Bearer {TOKEN}", "Accept": "application/vnd.github+json",
                                          "X-GitHub-Api-Version": "2022-11-28"})
    try:
        with urllib.request.urlopen(req, timeout=30) as r:
            return json.loads(r.read() or b"null")
    except urllib.error.HTTPError as e:
        print(f"::warning::{method} {path}: HTTP {e.code}")
        return None


def lijst(path, pages=5):
    out = []
    for p in range(1, pages + 1):
        sep = "&" if "?" in path else "?"
        data = api(f"{path}{sep}per_page=100&page={p}")
        if not isinstance(data, list):
            break
        out += data
        if len(data) < 100:
            break
    return out


def iso(s):
    return dt.datetime.fromisoformat(s.replace("Z", "+00:00"))


def ams(s):
    return iso(s).astimezone(AMS).strftime("%d-%m %H:%M")


def report_issue():
    for i in lijst(f"repos/{REPO}/issues?state=all&labels={LABEL}", pages=1):
        if i["title"] == TITLE and "pull_request" not in i:
            return i
    api(f"repos/{REPO}/labels", "POST", {"name": LABEL, "color": "BFD4F2",
                                        "description": "Dagelijks rapport (automatisch) / Daily report (automatic)"})
    body = ("Hier komt elke ochtend rond 09:00 (Nederlandse tijd) automatisch een rapport over Volume100: "
            "wat er veranderd is, nieuwe feedback en hoe vaak de testversies gedownload zijn.\n\n"
            "Every morning around 09:00 (Amsterdam) an automatic report about Volume100 is added here.\n")
    i = api(f"repos/{REPO}/issues", "POST", {"title": TITLE, "body": body, "labels": [LABEL]})
    if i is None:
        return {"number": 0, "body": body}
    api(f"repos/{REPO}/issues/{i['number']}", "PATCH", {"state": "closed", "state_reason": "completed"})
    return i


def main():
    force = os.environ.get("GITHUB_EVENT_NAME") != "schedule"
    local = now.astimezone(AMS)
    issue = report_issue()
    m = STATE_RE.search(issue.get("body") or "")
    state = json.loads(m.group(1)) if m else {}
    if not force:
        if local.hour not in (8, 9):
            print(f"Niet het juiste uur in Amsterdam ({local:%H:%M}), overslaan.")
            return
        if state.get("datum") == local.date().isoformat():
            print("Vandaag al gerapporteerd, overslaan.")
            return
    since = iso(state["tijd"]) if "tijd" in state else now - dt.timedelta(days=1)
    s = since.isoformat().replace("+00:00", "Z")

    commits = lijst(f"repos/{REPO}/commits?sha=main&since={s}")
    prs = [p for p in lijst(f"repos/{REPO}/pulls?state=all&sort=updated&direction=desc", pages=1)
           if iso(p["updated_at"]) > since]
    rels = sorted(lijst(f"repos/{REPO}/releases", pages=1), key=lambda r: r["published_at"] or "", reverse=True)
    issues = [i for i in lijst(f"repos/{REPO}/issues?state=all&since={s}")
              if "pull_request" not in i and LABEL not in [l["name"] for l in i["labels"]]]
    nieuwe_issues = [i for i in issues if iso(i["created_at"]) > since]
    open_issues = [i for i in lijst(f"repos/{REPO}/issues?state=open")
                   if "pull_request" not in i]
    reacties = [c for c in lijst(f"repos/{REPO}/issues/comments?since={s}") + lijst(f"repos/{REPO}/pulls/comments?since={s}")
                if iso(c["created_at"]) > since and c["user"]["login"] != OWNER and c["user"]["type"] != "Bot"]
    runs = (api(f"repos/{REPO}/actions/runs?branch=main&per_page=30") or {}).get("workflow_runs", [])

    oud = state.get("downloads", {})
    regels, totaal, erbij = [], 0, 0
    for r in rels:
        n = sum(a["download_count"] for a in r["assets"])
        d = n - oud.get(r["tag_name"], 0)
        totaal += n
        erbij += max(d, 0)
        regels.append((r, n, d))

    o = [f"## Dagrapport {local:%d-%m-%Y} ({local:%H:%M})",
         f"Over de periode sinds {ams(since.isoformat())}.", ""]
    o += ["### In het kort",
          f"- **Downloads:** {totaal} in totaal, **{erbij} erbij** sinds het vorige rapport.",
          f"- **Feedback:** {len(nieuwe_issues)} nieuwe meldingen, {len(reacties)} reacties van anderen, "
          f"{len(open_issues)} open in totaal.",
          f"- **Wijzigingen:** {len(commits)} op `main`, {sum(1 for p in prs if p['merged_at'] and iso(p['merged_at']) > since)} PR's samengevoegd, "
          f"{sum(1 for r, _, _ in regels if iso(r['published_at']) > since)} nieuwe testversies.", ""]

    o.append("### Feedback")
    if not nieuwe_issues and not reacties:
        o.append("Geen nieuwe feedback.")
    for i in nieuwe_issues:
        labels = ", ".join(l["name"] for l in i["labels"]) or "geen label"
        o.append(f"- Nieuw: [#{i['number']} {i['title']}]({i['html_url']}) door {i['user']['login']} ({labels})")
    for c in reacties:
        tekst = " ".join((c.get("body") or "").split())[:140]
        o.append(f"- Reactie van {c['user']['login']} op [{c['html_url'].split('/')[-1].split('#')[0]}]({c['html_url']}): {tekst}")
    nieuw_label = [i for i in open_issues if "nieuw" in [l["name"] for l in i["labels"]]]
    if nieuw_label:
        o.append(f"- Nog niet bekeken (label `nieuw`): " + ", ".join(f"[#{i['number']}]({i['html_url']})" for i in nieuw_label))
    o.append("")

    o.append("### Wijzigingen")
    if not commits and not prs:
        o.append("Geen wijzigingen.")
    for p in prs:
        st = "samengevoegd" if p["merged_at"] else ("open" if p["state"] == "open" else "gesloten")
        o.append(f"- PR [#{p['number']} {p['title']}]({p['html_url']}): {st}")
    for c in commits[:15]:
        o.append(f"- `{c['sha'][:7]}` {c['commit']['message'].splitlines()[0][:120]}")
    if len(commits) > 15:
        o.append(f"- ... en nog {len(commits) - 15} wijzigingen")
    o.append("")

    o += ["### Downloads per testversie", "| Testversie | Gepubliceerd | Downloads | Erbij |", "|---|---|---|---|"]
    for r, n, d in regels[:15]:
        o.append(f"| [{r['name'] or r['tag_name']}]({r['html_url']}) | {ams(r['published_at'])} | {n} | {'+' if d > 0 else ''}{d} |")
    o += [f"| **Totaal** | | **{totaal}** | **+{erbij}** |", "",
          "_GitHub telt elke download, ook die van jezelf, en laat niet zien wie het was. "
          "De vaste testerslink telt mee bij de testversie die op dat moment de nieuwste was._", ""]

    seen = {}
    for w in runs:
        seen.setdefault(w["name"], w)
    if seen:
        o.append("### Automatische controles op `main`")
        for name, w in seen.items():
            uitkomst = {"success": "geslaagd", "failure": "MISLUKT", "cancelled": "afgebroken"}.get(w["conclusion"], w["status"])
            o.append(f"- {name}: [{uitkomst}]({w['html_url']})")
        o.append("")
    o.append(f"@{OWNER} (automatisch rapport, zie `.github/workflows/dagrapport.yml`)")

    rapport = "\n".join(o)
    print(rapport)
    with open(os.environ.get("GITHUB_STEP_SUMMARY", os.devnull), "a") as f:
        f.write(rapport + "\n")
    api(f"repos/{REPO}/issues/{issue['number']}/comments", "POST", {"body": rapport})
    state = {"tijd": now.isoformat(), "datum": local.date().isoformat(),
             "downloads": {r["tag_name"]: n for r, n, _ in regels}}
    body = STATE_RE.sub("", issue.get("body") or "").rstrip() + f"\n\n<!-- stand: {json.dumps(state)} -->\n"
    api(f"repos/{REPO}/issues/{issue['number']}", "PATCH", {"body": body})


if __name__ == "__main__":
    sys.exit(main())
