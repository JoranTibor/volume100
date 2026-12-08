// SPDX-License-Identifier: GPL-3.0-or-later
package app.volume100.ui

import androidx.compose.runtime.Composable

/**
 * Play Store build: no donation card. Google Play only allows donations through its own
 * billing (or to registered charities), so this build contains no Ko-fi link at all.
 * The GitHub/F-Droid build has the real card in src/github.
 */
@Composable
fun SupportCard() = Unit
