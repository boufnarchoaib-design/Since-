package com.since.timetracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.since.timetracker.data.DateMath
import com.since.timetracker.data.DisplayConfig
import com.since.timetracker.data.LockCounter
import com.since.timetracker.data.Moment
import com.since.timetracker.ui.theme.SinceTheme
import java.util.Locale

/** Chooses what the lock screen and the reminders show. [sample] is only used for the previews. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DisplayPanes(
    display: DisplayConfig,
    sample: Moment,
    hideDetails: Boolean,
    onChange: (DisplayConfig) -> Unit
) {
    val c = SinceTheme.colors
    SincePane(title = "What the lock screen shows") {
        LockPreview(display, sample, hideDetails)
        Spacer(Modifier.height(8.dp))
        SinceSwitchRow(
            title = "Emoji",
            checked = display.lockIcon,
            onCheckedChange = { onChange(display.copy(lockIcon = it)) }
        )
        SinceSwitchRow(
            title = "Title",
            checked = display.lockTitle,
            onCheckedChange = { onChange(display.copy(lockTitle = it)) }
        )
        SinceSwitchRow(
            title = "Date",
            subtitle = "Adds a line, so the widget may need more height",
            checked = display.lockDate,
            onCheckedChange = { onChange(display.copy(lockDate = it)) }
        )
        Spacer(Modifier.height(8.dp))
        Text("Counter", color = c.muted, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LockCounter.entries.forEach { counter ->
                Chip(
                    label = counter.label,
                    selected = display.lockCounter == counter,
                    onClick = { onChange(display.copy(lockCounter = counter)) }
                )
            }
        }
        if (hideDetails) HiddenNote()
    }

    SincePane(title = "What reminders show") {
        val message = sample.notif.resolvedMessage(
            display.subject(sample),
            maxOf(1, DateMath.calc(sample.date).totalDays)
        )
        val text = display.alertText(sample, message, "You have a reminder")
        PreviewBox {
            Text(
                text = if (hideDetails) "Since" else text.title,
                color = c.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val body = if (hideDetails) "You have a reminder" else text.body
            if (body.isNotEmpty()) Text(body, color = c.text, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.height(8.dp))
        SinceSwitchRow(
            title = "Emoji",
            checked = display.alertIcon,
            onCheckedChange = { onChange(display.copy(alertIcon = it)) }
        )
        SinceSwitchRow(
            title = "Title",
            subtitle = "A message you wrote yourself is shown as written",
            checked = display.alertTitle,
            onCheckedChange = { onChange(display.copy(alertTitle = it)) }
        )
        SinceSwitchRow(
            title = "Message",
            subtitle = "The day count or your own message",
            checked = display.alertMessage,
            onCheckedChange = { onChange(display.copy(alertMessage = it)) }
        )
        if (hideDetails) HiddenNote()
    }
}

@Composable
private fun HiddenNote() {
    Spacer(Modifier.height(8.dp))
    Text(
        text = "Hide details in notifications is on, so titles, dates and messages stay hidden.",
        color = SinceTheme.colors.muted,
        fontSize = 12.sp
    )
}

@Composable
private fun LockPreview(display: DisplayConfig, sample: Moment, hideDetails: Boolean) {
    val c = SinceTheme.colors
    val row = display.lockRow(sample, hideDetails)
    PreviewBox {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = row.title,
                    color = c.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (row.date.isNotEmpty()) Text(row.date, color = c.muted, fontSize = 12.sp, maxLines = 1)
            }
            if (row.count.isNotEmpty()) Text(row.count, color = c.accent, fontSize = 16.sp, maxLines = 1)
            row.clock?.let { Text(clockText(it.clockMillis), color = c.text, fontSize = 14.sp, maxLines = 1) }
            if (row.label.isNotEmpty()) Text(row.label, color = c.muted, fontSize = 12.sp, maxLines = 1)
        }
    }
}

@Composable
private fun PreviewBox(content: @Composable () -> Unit) {
    val c = SinceTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(c.bg2)
            .border(1.dp, c.border, RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) { content() }
}

private fun clockText(millis: Long): String {
    val seconds = millis / 1000
    return "%d:%02d:%02d".format(Locale.US, seconds / 3600, seconds / 60 % 60, seconds % 60)
}
