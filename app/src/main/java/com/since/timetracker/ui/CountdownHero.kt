package com.since.timetracker.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import com.since.timetracker.data.DateMath
import com.since.timetracker.data.Moment
import com.since.timetracker.ui.theme.SinceTheme
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

/** Large live countdown. The ring fills from the day the date was added until the day arrives. */
@Composable
internal fun CountdownHero(moment: Moment) {
    val c = SinceTheme.colors
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            // Wake just after each full second so no digit is skipped
            delay(1000L - System.currentTimeMillis() % 1000L)
            now = System.currentTimeMillis()
        }
    }

    val time = DateMath.timeParts(moment.date, Calendar.getInstance().apply { timeInMillis = now })
    val arrived = !time.future
    val days = if (arrived) 0 else time.days
    val seconds = if (arrived) 0 else (time.clockMillis / 1000L).toInt()
    val clock = listOf(seconds / 3600 to "HRS", seconds / 60 % 60 to "MIN", seconds % 60 to "SEC")

    val progress by animateFloatAsState(
        targetValue = DateMath.countdownProgress(moment.created, moment.date, now),
        animationSpec = tween(900),
        label = "progress"
    )

    val haptics = LocalHapticFeedback.current
    val pulse = remember { Animatable(1f) }
    var wasCounting by remember { mutableStateOf(false) }
    LaunchedEffect(arrived) {
        if (!arrived) {
            wasCounting = true
        } else if (wasCounting) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            repeat(3) {
                pulse.animateTo(1.05f, tween(220))
                pulse.animateTo(1f, tween(320))
            }
        }
    }

    val spoken = if (arrived) {
        "Countdown finished. The day is here"
    } else {
        "${DateMath.plural(days, "day")}, ${DateMath.plural(clock[0].first, "hour")}, " +
            "${DateMath.plural(clock[1].first, "minute")} left"
    }
    BoxWithConstraints(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = spoken }
    ) {
        val ring = maxWidth.coerceAtMost(320.dp)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(ring)
                .scale(pulse.value)
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val width = 10.dp.toPx()
                val topLeft = Offset(width / 2, width / 2)
                val arc = Size(size.width - width, size.height - width)
                val stroke = Stroke(width, cap = StrokeCap.Round)
                drawArc(c.border, 0f, 360f, false, topLeft, arc, style = stroke)
                drawArc(
                    brush = Brush.linearGradient(listOf(c.accent, c.accent2)),
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arc,
                    style = stroke
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val dayText = days.toString()
                val daySize = ring * (if (dayText.length > 4) 0.20f else 0.27f)
                RollingNumber(dayText, daySize, c.accent, FontWeight.Light)
                UnitLabel(
                    if (arrived) "THE DAY IS HERE" else if (days == 1) "DAY" else "DAYS",
                    if (arrived) c.accent else c.muted
                )
                Spacer(Modifier.height(ring * 0.04f))
                Row(horizontalArrangement = Arrangement.spacedBy(ring * 0.05f)) {
                    clock.forEach { (value, label) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            RollingNumber("%02d".format(Locale.US, value), ring * 0.13f, c.text, FontWeight.Normal)
                            UnitLabel(label, c.muted)
                        }
                    }
                }
            }
        }
    }
}

/** Sized in dp, not sp: these numbers are already large and must stay inside the ring. */
@Composable
private fun RollingNumber(text: String, height: Dp, color: Color, weight: FontWeight) {
    val fontSize = with(LocalDensity.current) { height.toSp() }
    Row {
        text.forEach { digit ->
            AnimatedContent(
                targetState = digit,
                transitionSpec = {
                    (slideInVertically(tween(320)) { -it / 2 } + fadeIn(tween(320)))
                        .togetherWith(slideOutVertically(tween(320)) { it / 2 } + fadeOut(tween(200)))
                        .using(SizeTransform(clip = false))
                },
                label = "digit"
            ) { shown ->
                Text(
                    text = shown.toString(),
                    color = color,
                    fontSize = fontSize,
                    lineHeight = fontSize,
                    fontWeight = weight,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }
    }
}

@Composable
private fun UnitLabel(text: String, color: Color) {
    val density = LocalDensity.current
    Text(
        text = text,
        color = color,
        fontSize = with(density) { 11.dp.toSp() },
        lineHeight = with(density) { 14.dp.toSp() },
        letterSpacing = with(density) { 1.5.dp.toSp() },
        fontWeight = FontWeight.Medium
    )
}
