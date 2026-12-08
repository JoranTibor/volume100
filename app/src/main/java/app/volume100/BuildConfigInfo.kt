// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100

import android.content.Context

/** Version shown in the app, e.g. "0.2.0 (build 12)". */
object BuildConfigInfo {
    fun versionName(context: Context): String =
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            .getOrNull() ?: "?"
}
