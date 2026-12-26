package com.since.timetracker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.since.timetracker.data.AttemptPolicy
import com.since.timetracker.ui.theme.SinceTheme
import kotlinx.coroutines.launch

/** [onSubmitPin] returns an error to show, or null if the PIN was accepted. */
@Composable
fun LockScreen(
    canUseBiometric: Boolean,
    hasPin: Boolean,
    title: String = "Unlock Since",
    subtitle: String = "Enter your PIN to continue",
    onSubmitPin: suspend (String) -> String?,
    waitMillis: () -> Long = { 0L },
    onRequestBiometric: () -> Unit,
    onForgotPin: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null
) {
    if (onCancel != null) BackHandler(onBack = onCancel)
    val c = SinceTheme.colors
    var entered by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    var attempts by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val wait = rememberWait(attempts, waitMillis)

    fun pressDigit(digit: String) {
        if (entered.length >= 4 || wait > 0L) return
        errorText = null
        val next = entered + digit
        entered = next
        if (next.length == 4) {
            // The four filled dots also block more digits until the check is done
            scope.launch {
                errorText = onSubmitPin(next)
                attempts++
                entered = ""
            }
        }
    }

    SinceBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = buildAnnotatedString {
                    append("Since")
                    withStyle(SpanStyle(color = c.accent, fontStyle = FontStyle.Italic)) {
                        append(".")
                    }
                },
                fontFamily = FontFamily.Serif,
                fontSize = 38.sp,
                color = c.text
            )
            Spacer(Modifier.height(10.dp))
            Text(text = title, color = c.text, fontSize = 18.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (wait > 0L) "Too many attempts. Try again in ${AttemptPolicy.waitText(wait)}"
                else errorText ?: subtitle,
                color = if (wait > 0L || errorText != null) c.danger else c.muted,
                fontSize = 13.sp
            )

            if (hasPin) {
                Spacer(Modifier.height(28.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    for (i in 0 until 4) {
                        val filled = i < entered.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(if (filled) c.accent else Color.Transparent)
                                .border(
                                    1.5.dp,
                                    if (filled) c.accent else c.muted,
                                    CircleShape
                                )
                        )
                    }
                }

                Spacer(Modifier.height(34.dp))
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf(if (canUseBiometric) "FP" else "", "0", "⌫")
                )
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            row.forEach { key ->
                                if (key.isEmpty()) {
                                    Spacer(Modifier.size(72.dp))
                                } else {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .size(72.dp)
                                            .clip(CircleShape)
                                            .background(c.card)
                                            .border(1.dp, c.border, CircleShape)
                                            .clickable {
                                                when (key) {
                                                    "⌫" -> {
                                                        if (entered.length in 1..3) {
                                                            entered = entered.dropLast(1)
                                                        }
                                                    }
                                                    "FP" -> onRequestBiometric()
                                                    else -> pressDigit(key)
                                                }
                                            }
                                    ) {
                                        Text(
                                            text = if (key == "FP") "🔒" else key,
                                            color = c.text,
                                            fontSize = if (key == "FP" || key == "⌫") 22.sp else 24.sp,
                                            fontWeight = FontWeight.Light
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (canUseBiometric) {
                Spacer(Modifier.height(32.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(c.accent.copy(alpha = 0.18f))
                        .border(1.5.dp, c.accent, CircleShape)
                        .clickable(onClick = onRequestBiometric)
                ) {
                    Text("🔒", fontSize = 32.sp)
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Tap to unlock with biometrics",
                    color = c.accent,
                    fontSize = 14.sp
                )
            }

            if (onForgotPin != null) {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "Forgot PIN?",
                    color = c.accent,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clickable(onClick = onForgotPin)
                        .padding(8.dp)
                )
            }

            if (onCancel != null) {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "Cancel",
                    color = c.muted,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clickable(onClick = onCancel)
                        .padding(8.dp)
                )
            }
        }
    }
}
