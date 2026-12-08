// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.volume100.R

/** Ko-fi page of the maker. Opened in the user's own browser; the app itself has no internet access. */
const val DONATE_URL = "https://ko-fi.com/jorantibor"

/**
 * Optional "support the maker" card. Purely a link: nothing is unlocked by donating,
 * and the app never sends anything itself (no INTERNET permission).
 */
@Composable
fun SupportCard() {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.support_title), style = MaterialTheme.typography.titleSmall)
            Text(stringResource(R.string.support_text), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DONATE_URL)))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(context, DONATE_URL, Toast.LENGTH_LONG).show()
                }
            }) { Text(stringResource(R.string.support_button)) }
        }
    }
}
