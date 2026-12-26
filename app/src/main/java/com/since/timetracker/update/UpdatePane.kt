package com.since.timetracker.update

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.since.timetracker.BuildConfig
import com.since.timetracker.ui.SinceButton
import com.since.timetracker.ui.SincePane
import com.since.timetracker.ui.SinceSwitchRow
import com.since.timetracker.ui.theme.SinceTheme

@Composable
fun UpdatePane(status: String?, busy: Boolean, onUpdate: () -> Unit) {
    val context = LocalContext.current
    val c = SinceTheme.colors
    var enabled by remember { mutableStateOf(AppUpdater.isEnabled(context)) }
    SincePane(title = "Updates") {
        Text(text = "Version ${BuildConfig.VERSION_NAME}", color = c.text, fontSize = 14.sp)
        if (!AppUpdater.supported) {
            Text(text = "Debug builds don’t update themselves.", color = c.muted, fontSize = 13.sp)
            return@SincePane
        }
        if (status != null) {
            Text(text = status, color = c.muted, fontSize = 13.sp)
        }
        Spacer(Modifier.height(10.dp))
        SinceSwitchRow(
            title = "Automatic updates",
            subtitle = "Checks GitHub once a day",
            checked = enabled,
            onCheckedChange = {
                enabled = it
                AppUpdater.setEnabled(context, it)
            }
        )
        Spacer(Modifier.height(10.dp))
        SinceButton(
            text = if (busy) "Please wait…" else "Check for updates",
            compact = true,
            onClick = { if (!busy) onUpdate() }
        )
    }
}
