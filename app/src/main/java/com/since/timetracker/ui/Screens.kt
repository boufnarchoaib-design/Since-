package com.since.timetracker.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.since.timetracker.R
import com.since.timetracker.data.AppLockConfig
import com.since.timetracker.data.CATEGORIES
import com.since.timetracker.data.CounterDisplayMode
import com.since.timetracker.data.DateMath
import com.since.timetracker.data.DisplayConfig
import com.since.timetracker.data.EMOJIS
import com.since.timetracker.data.MediaStorage
import com.since.timetracker.data.Moment
import com.since.timetracker.data.NotifConfig
import com.since.timetracker.data.NotifFrequency
import com.since.timetracker.data.PhotoItem
import com.since.timetracker.data.PrivacyConfig
import com.since.timetracker.data.SortMode
import com.since.timetracker.data.ThemeMode
import com.since.timetracker.data.Ymd
import com.since.timetracker.lockscreen.LockScreenUpdater
import com.since.timetracker.ui.theme.SinceColors
import com.since.timetracker.ui.theme.SinceTheme
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

@Composable
fun SinceBackground(content: @Composable () -> Unit) {
    val c = SinceTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .background(
                Brush.radialGradient(
                    colors = listOf(c.accent.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(900f, -120f),
                    radius = 1200f
                )
            )
            .background(
                Brush.radialGradient(
                    colors = listOf(c.accent2.copy(alpha = 0.14f), Color.Transparent),
                    center = Offset(-120f, 620f),
                    radius = 950f
                )
            )
    ) {
        content()
    }
}

/** Readable text colour on the accent gradient, which is pale in dark theme and deep in light theme. */
private fun onAccent(c: SinceColors) = if (c.isDark) Color(0xFF0A0A0C) else Color.White

@Composable
internal fun SinceIconButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = SinceTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Text(text = label, color = c.text, fontSize = 17.sp)
    }
}

@Composable
internal fun SincePane(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val c = SinceTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(c.card)
            .border(1.dp, c.border, RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title.uppercase(Locale.getDefault()),
                color = c.muted,
                fontSize = 11.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Medium
            )
            if (trailing != null) trailing()
        }
        content()
    }
}

@Composable
internal fun SinceButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    danger: Boolean = false,
    compact: Boolean = false
) {
    val c = SinceTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val base = modifier
        .fillMaxWidth()
        .clip(shape)
        .let { m ->
            if (primary) {
                m.background(Brush.linearGradient(listOf(c.accent, c.accent2)))
            } else {
                m.background(c.card).border(1.dp, c.border, shape)
            }
        }
        .clickable(onClick = onClick)
        .padding(vertical = if (compact) 10.dp else 13.dp, horizontal = 12.dp)

    Box(contentAlignment = Alignment.Center, modifier = base) {
        Text(
            text = text,
            color = when {
                primary -> onAccent(c)
                danger -> c.danger
                else -> c.text
            },
            fontSize = if (compact) 14.sp else 15.sp,
            fontWeight = if (primary) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun sinceTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = SinceTheme.colors.text,
    unfocusedTextColor = SinceTheme.colors.text,
    focusedContainerColor = SinceTheme.colors.card,
    unfocusedContainerColor = SinceTheme.colors.card,
    focusedBorderColor = SinceTheme.colors.accent,
    unfocusedBorderColor = SinceTheme.colors.border,
    cursorColor = SinceTheme.colors.accent,
    focusedPlaceholderColor = SinceTheme.colors.muted,
    unfocusedPlaceholderColor = SinceTheme.colors.muted
)

@Composable
internal fun SinceSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = SinceTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Text(text = subtitle, color = c.muted, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF0A0A0C),
                checkedTrackColor = c.accent,
                uncheckedThumbColor = c.muted,
                uncheckedTrackColor = c.bg2,
                uncheckedBorderColor = c.border
            )
        )
    }
}

@Composable
internal fun Chip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    small: Boolean = false
) {
    val c = SinceTheme.colors
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) c.accent.copy(alpha = 0.14f) else c.card)
            .border(1.dp, if (selected) c.accent else c.border, CircleShape)
            .clickable(onClick = onClick)
            .padding(
                horizontal = if (small) 12.dp else 14.dp,
                vertical = if (small) 6.dp else 8.dp
            )
    ) {
        Text(
            text = label,
            color = if (selected) c.accent else if (small) c.muted else c.text,
            fontSize = if (small) 12.sp else 13.sp,
            maxLines = 1
        )
    }
}

@Composable
fun HomeScreen(
    moments: List<Moment>,
    sort: SortMode,
    onSortChange: (SortMode) -> Unit,
    onOpenMoment: (Moment) -> Unit,
    onAddClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val c = SinceTheme.colors
    var query by rememberSaveable { mutableStateOf("") }
    var activeCategory by rememberSaveable { mutableStateOf("") }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val usedCategories = remember(moments) {
        moments.mapNotNull { it.category.takeIf(String::isNotBlank) }.distinct().sorted()
    }
    LaunchedEffect(usedCategories) {
        if (activeCategory.isNotEmpty() && activeCategory !in usedCategories) {
            activeCategory = ""
        }
    }

    val filtered = remember(moments, query, activeCategory, sort) {
        val q = query.trim().lowercase(Locale.getDefault())
        moments.filter { m ->
            (activeCategory.isEmpty() || m.category == activeCategory) &&
                (q.isEmpty() || "${m.title} ${m.description} ${m.category}"
                    .lowercase(Locale.getDefault()).contains(q))
        }.sortedWith(
            compareByDescending<Moment> { it.pinned }.thenComparator { a, b ->
                when (sort) {
                    SortMode.RECENTLY_ADDED -> b.created.compareTo(a.created)
                    SortMode.TITLE_AZ -> a.title.compareTo(b.title, ignoreCase = true)
                    SortMode.NEXT_ANNIVERSARY ->
                        DateMath.nextAnniversary(a.date).daysLeft.compareTo(
                            DateMath.nextAnniversary(b.date).daysLeft
                        )
                    SortMode.OLDEST -> a.date.compareTo(b.date)
                    SortMode.NEWEST -> b.date.compareTo(a.date)
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 520.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = buildAnnotatedString {
                            append("Since")
                            withStyle(SpanStyle(color = c.accent, fontStyle = FontStyle.Italic)) {
                                append(".")
                            }
                        },
                        fontFamily = FontFamily.Serif,
                        fontSize = 34.sp,
                        letterSpacing = (-0.5).sp,
                        color = c.text
                    )
                    Text(
                        text = if (moments.isEmpty()) "Time, quietly counted"
                        else "${DateMath.plural(moments.size, "moment")} kept",
                        color = c.muted,
                        fontSize = 14.sp
                    )
                }
                SinceIconButton(label = "⚙︎", onClick = onSettingsClick)
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search dates", fontSize = 15.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = sinceTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                Box {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.card)
                            .border(1.dp, c.border, RoundedCornerShape(14.dp))
                            .clickable { sortMenuExpanded = true }
                            .padding(horizontal = 14.dp, vertical = 16.dp)
                    ) {
                        Text(
                            text = sort.label,
                            color = c.text,
                            fontSize = 14.sp,
                            maxLines = 1
                        )
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        SortMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(mode.label) },
                                onClick = {
                                    sortMenuExpanded = false
                                    onSortChange(mode)
                                }
                            )
                        }
                    }
                }
            }

            if (usedCategories.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(top = 12.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Chip(
                        label = "All",
                        selected = activeCategory.isEmpty(),
                        onClick = { activeCategory = "" },
                        small = true
                    )
                    usedCategories.forEach { cat ->
                        Chip(
                            label = cat,
                            selected = activeCategory == cat,
                            onClick = { activeCategory = cat },
                            small = true
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 60.dp, start = 20.dp, end = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (moments.isEmpty()) "⏳" else "🔎",
                        fontSize = 54.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (moments.isEmpty()) {
                            "Save a date that matters.\nWe’ll remind you how far you’ve come."
                        } else {
                            "Nothing matches your filter."
                        },
                        color = c.muted,
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }) { moment ->
                        MomentCard(moment = moment, onClick = { onOpenMoment(moment) })
                    }
                }
            }
        }

        // Floating Action Button
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = 22.dp)
                .size(62.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(c.accent, c.accent2)))
                .clickable(onClick = onAddClick)
        ) {
            Text("+", color = onAccent(c), fontSize = 30.sp, fontWeight = FontWeight.Light)
        }
    }
}

@Composable
private fun MomentCard(moment: Moment, onClick: () -> Unit) {
    val c = SinceTheme.colors
    val diff = remember(moment.date) { DateMath.calc(moment.date) }
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(c.card, Color.Transparent)))
            .border(1.dp, c.border, shape)
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.bg2)
                    .border(1.dp, c.border, RoundedCornerShape(18.dp))
            ) {
                Text(text = moment.icon, fontSize = 26.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = moment.title,
                        color = c.text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (moment.isPrivate) {
                        Text(text = "🔒", fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp))
                    }
                    if (moment.pinned) {
                        Text(text = "📌", fontSize = 11.sp, modifier = Modifier.padding(start = 6.dp))
                    }
                }
                Text(
                    text = "${DateMath.formatDate(moment.date)} · ${DateMath.headText(diff)}",
                    color = c.muted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = DateMath.formatNumber(diff.totalDays),
                    color = c.accent,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Light,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Text(
                    text = if (diff.future) "DAYS LEFT" else "DAYS",
                    color = c.muted,
                    fontSize = 10.sp,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

@Composable
fun DetailScreen(
    moment: Moment,
    counterMode: CounterDisplayMode,
    onCycleCounterMode: () -> Unit,
    onBack: () -> Unit,
    onShareText: () -> Unit,
    onShareCard: () -> Unit,
    onTogglePin: () -> Unit,
    lockNotification: Boolean,
    onToggleLockScreen: () -> Unit,
    privacy: PrivacyConfig,
    onTogglePrivate: () -> Unit,
    onLockNotificationChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onOpenNotifications: () -> Unit,
    onAddCustomMilestone: (Int) -> Unit,
    onRemoveCustomMilestone: (Int) -> Unit,
    onAddPhoto: () -> Unit,
    onDeletePhoto: (PhotoItem) -> Unit,
    onAddNote: (String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onDelete: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = SinceTheme.colors
    val context = LocalContext.current

    var secondTick by remember { mutableIntStateOf(0) }
    var confirmDelete by remember(moment.id) { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showMilestoneDialog by rememberSaveable { mutableStateOf(false) }
    var milestoneInput by rememberSaveable { mutableStateOf("") }
    var showNoteDialog by rememberSaveable { mutableStateOf(false) }
    var noteInput by rememberSaveable { mutableStateOf("") }
    var viewingPhoto by remember { mutableStateOf<PhotoItem?>(null) }

    LaunchedEffect(moment.id) {
        while (true) {
            delay(1000L)
            secondTick++
        }
    }

    val today = remember(secondTick) { DateMath.today() }
    val diff = remember(moment.date, today) { DateMath.calc(moment.date, today) }
    // Stays on after zero so the finished countdown remains visible until the screen is left
    val showCountdown = remember(moment.id, moment.date) { diff.future }
    val hours = remember(moment.date, today, secondTick / 60) { DateMath.elapsedHours(moment.date) }
    val timeOnly = remember(diff.future, secondTick) { DateMath.timeOnlyClockText(diff.future) }
    val ann = remember(moment.date, today) { DateMath.nextAnniversary(moment.date, today) }
    val milestones = remember(moment.date, moment.notif.customMilestones, today) {
        DateMath.milestones(moment.date, moment.notif.customMilestones)
    }

    val heroText = when (counterMode) {
        CounterDisplayMode.YMD -> DateMath.compactBreakdown(diff)
        CounterDisplayMode.DAYS -> DateMath.formatNumber(diff.totalDays)
        CounterDisplayMode.WEEKS -> DateMath.formatNumber(diff.weeks)
        CounterDisplayMode.HOURS -> DateMath.formatNumber(hours)
    }
    val heroUnit = when (counterMode) {
        CounterDisplayMode.YMD -> if (diff.future) "UNTIL" else "ELAPSED"
        CounterDisplayMode.DAYS -> if (diff.future) "DAYS UNTIL" else "DAYS SINCE"
        CounterDisplayMode.WEEKS -> if (diff.future) "WEEKS UNTIL" else "WEEKS SINCE"
        CounterDisplayMode.HOURS -> if (diff.future) "HOURS UNTIL" else "HOURS SINCE"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 48.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SinceIconButton(label = "←", onClick = onBack)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SinceIconButton(label = "↗", onClick = { showShareDialog = true })
                SinceIconButton(label = if (moment.pinned) "📌" else "📍", onClick = onTogglePin)
                SinceIconButton(label = "✎", onClick = onEdit)
            }
        }

        Spacer(Modifier.height(18.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(c.bg2)
                    .border(1.dp, c.border, RoundedCornerShape(28.dp))
            ) {
                Text(text = moment.icon, fontSize = 44.sp)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = moment.title,
                fontFamily = FontFamily.Serif,
                fontSize = 26.sp,
                color = c.text,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            // The countdown is more exact, and rounding both ways would make them disagree
            if (!(showCountdown && diff.future)) {
                Text(
                    text = DateMath.headText(diff),
                    color = c.muted,
                    fontSize = 15.sp
                )
            }
            Spacer(Modifier.height(12.dp))

            if (showCountdown) {
                CountdownHero(moment)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = when {
                        !diff.future || counterMode == CounterDisplayMode.DAYS -> DateMath.formatDate(moment.date)
                        counterMode == CounterDisplayMode.YMD -> heroText
                        else -> "$heroText ${counterMode.label.lowercase()} left"
                    },
                    color = c.muted,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onCycleCounterMode)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            } else Column( // Tappable counter to cycle between Y/M/D, Total Days, Weeks, Hours
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onCycleCounterMode)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Text(
                    text = heroText,
                    fontSize = when {
                        counterMode == CounterDisplayMode.YMD -> 44.sp
                        heroText.length > 6 -> 48.sp
                        else -> 64.sp
                    },
                    fontWeight = FontWeight.ExtraLight,
                    letterSpacing = (-1.5).sp,
                    textAlign = TextAlign.Center,
                    style = TextStyle(
                        brush = Brush.linearGradient(listOf(c.accent, c.accent2)),
                        fontFeatureSettings = "tnum"
                    )
                )
                Text(
                    text = "$timeOnly · $heroUnit",
                    color = c.muted,
                    fontSize = 13.sp,
                    letterSpacing = 1.8.sp,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Tap counter to switch view",
                    color = c.muted.copy(alpha = 0.7f),
                    fontSize = 11.sp
                )
            }
        }

        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                diff.years to "YEARS",
                diff.months to "MONTHS",
                diff.weeks to "WEEKS",
                diff.days to "DAYS"
            ).forEach { (value, label) ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(c.card)
                        .border(1.dp, c.border, RoundedCornerShape(18.dp))
                        .padding(vertical = 12.dp, horizontal = 4.dp)
                ) {
                    Text(
                        text = DateMath.formatNumber(value),
                        color = c.text,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Light,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                    Text(
                        text = label,
                        color = c.muted,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        SincePane(title = "Original date") {
            Text(
                text = DateMath.formatDate(moment.date) +
                    if (moment.category.isNotBlank()) " · ${moment.category}" else "",
                color = c.text,
                fontSize = 14.sp
            )
        }

        SincePane(title = "Next anniversary") {
            val annText = when {
                ann.future -> "Event date in ${DateMath.plural(ann.daysLeft, "day")}"
                ann.daysLeft == 0 -> "Today — ${DateMath.ordinal(ann.age)} anniversary 🎉"
                else -> "${DateMath.formatDate(ann.date)} · ${DateMath.ordinal(ann.age)} anniversary in ${DateMath.plural(ann.daysLeft, "day")}"
            }
            Text(text = annText, color = c.text, fontSize = 14.sp)
        }

        SincePane(
            title = "Milestones",
            trailing = {
                Text(
                    text = "+ Custom",
                    color = c.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable {
                        milestoneInput = ""
                        showMilestoneDialog = true
                    }
                )
            }
        ) {
            milestones.forEachIndexed { idx, m ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${DateMath.formatNumber(m.days)} days",
                            color = c.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (m.isCustom) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "custom",
                                color = c.accent,
                                fontSize = 10.sp,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(c.accent.copy(alpha = 0.14f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val whenText = when {
                            m.daysLeft == 0 -> "Today 🎉"
                            m.daysLeft < 0 -> "${DateMath.plural(-m.daysLeft, "day")} ago"
                            else -> "in ${DateMath.plural(m.daysLeft, "day")}"
                        }
                        Text(
                            text = "${DateMath.formatDate(m.date)} · $whenText",
                            color = c.muted,
                            fontSize = 12.sp,
                            textAlign = TextAlign.End
                        )
                        if (m.isCustom) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "×",
                                color = c.danger,
                                fontSize = 16.sp,
                                modifier = Modifier
                                    .clickable { onRemoveCustomMilestone(m.days) }
                                    .padding(horizontal = 4.dp)
                            )
                        }
                    }
                }
                if (idx < milestones.lastIndex) {
                    HorizontalDivider(color = c.border)
                }
            }
        }

        if (moment.description.isNotBlank()) {
            SincePane(title = "Story") {
                Text(text = moment.description, color = c.text, fontSize = 14.sp, lineHeight = 22.sp)
            }
        }

        // Photos pane
        SincePane(
            title = "Photos",
            trailing = {
                Text(
                    text = "+ Add photo",
                    color = c.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable(onClick = onAddPhoto)
                )
            }
        ) {
            if (moment.photos.isEmpty()) {
                Text(
                    text = "No photos yet. Attach a memory to keep with this date.",
                    color = c.muted,
                    fontSize = 13.sp
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    moment.photos.forEach { photo ->
                        val bmp = remember(photo.fileName) {
                            MediaStorage.loadBitmap(context, photo.fileName, 400)
                        }
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(c.bg2)
                                .border(1.dp, c.border, RoundedCornerShape(16.dp))
                                .clickable { viewingPhoto = photo }
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Moment photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    "🖼",
                                    fontSize = 24.sp,
                                    modifier = Modifier.align(Alignment.Center)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Timestamped journal notes pane
        SincePane(
            title = "Journal notes",
            trailing = {
                Text(
                    text = "+ Add note",
                    color = c.accent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable {
                        noteInput = ""
                        showNoteDialog = true
                    }
                )
            }
        ) {
            if (moment.journal.isEmpty()) {
                Text(
                    text = "Add timestamped notes as this memory grows.",
                    color = c.muted,
                    fontSize = 13.sp
                )
            } else {
                moment.journal.sortedByDescending { it.timestamp }.forEachIndexed { idx, note ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = DateMath.formatTimestamp(note.timestamp),
                                color = c.muted,
                                fontSize = 11.sp
                            )
                            Text(
                                text = "Delete",
                                color = c.danger,
                                fontSize = 11.sp,
                                modifier = Modifier.clickable { onDeleteNote(note.id) }
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = note.text,
                            color = c.text,
                            fontSize = 14.sp,
                            lineHeight = 20.sp
                        )
                    }
                    if (idx < moment.journal.lastIndex) {
                        HorizontalDivider(color = c.border)
                    }
                }
            }
        }

        SincePane(title = "Lock screen") {
            SinceSwitchRow(
                title = "Show on lock screen",
                subtitle = if (moment.lockScreen && moment.isPrivate && privacy.hideOnLockScreen) {
                    "Hidden for now because this date is private"
                } else {
                    "Up to ${LockScreenUpdater.MAX_DATES} dates"
                },
                checked = moment.lockScreen,
                onCheckedChange = { onToggleLockScreen() }
            )
            if (moment.lockScreen) {
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = c.border)
                Spacer(Modifier.height(10.dp))
                LockScreenOptions(lockNotification, onLockNotificationChange)
            }
        }

        SincePane(title = "Privacy") {
            SinceSwitchRow(
                title = "Private",
                subtitle = privacy.summary(),
                checked = moment.isPrivate,
                onCheckedChange = { onTogglePrivate() }
            )
        }

        SincePane(title = "Notifications") {
            Text(text = moment.notif.summary(), color = c.text, fontSize = 14.sp)
            Spacer(Modifier.height(10.dp))
            SinceButton(text = "Notification settings", onClick = onOpenNotifications)
        }

        SinceButton(
            text = if (confirmDelete) "Tap again to delete for good" else "Delete",
            danger = true,
            onClick = {
                if (confirmDelete) onDelete() else confirmDelete = true
            }
        )
    }

    // Share options dialog
    if (showShareDialog) {
        AlertDialog(
            onDismissRequest = { showShareDialog = false },
            containerColor = c.bg2,
            titleContentColor = c.text,
            textContentColor = c.muted,
            title = { Text("Share moment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SinceButton(
                        text = "Share styled card (image)",
                        primary = true,
                        compact = true,
                        onClick = {
                            showShareDialog = false
                            onShareCard()
                        }
                    )
                    SinceButton(
                        text = "Share as text",
                        compact = true,
                        onClick = {
                            showShareDialog = false
                            onShareText()
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showShareDialog = false }) {
                    Text("Close", color = c.muted)
                }
            }
        )
    }

    // Add custom milestone dialog
    if (showMilestoneDialog) {
        AlertDialog(
            onDismissRequest = { showMilestoneDialog = false },
            containerColor = c.bg2,
            titleContentColor = c.text,
            title = { Text("Custom milestone") },
            text = {
                OutlinedTextField(
                    value = milestoneInput,
                    onValueChange = { v -> milestoneInput = v.filter { it.isDigit() }.take(6) },
                    placeholder = { Text("e.g. 250 or 777 days") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = sinceTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val days = milestoneInput.toIntOrNull()
                        if (days != null && days in 1..100_000) {
                            onAddCustomMilestone(days)
                            showMilestoneDialog = false
                        }
                    }
                ) {
                    Text("Add", color = c.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMilestoneDialog = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
        )
    }

    // Add journal note dialog
    if (showNoteDialog) {
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            containerColor = c.bg2,
            titleContentColor = c.text,
            title = { Text("New journal note") },
            text = {
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { if (it.length <= 2000) noteInput = it },
                    placeholder = { Text("Write a note for today...") },
                    minLines = 3,
                    colors = sinceTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = noteInput.trim()
                        if (trimmed.isNotEmpty()) {
                            onAddNote(trimmed)
                            showNoteDialog = false
                        }
                    }
                ) {
                    Text("Save", color = c.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNoteDialog = false }) {
                    Text("Cancel", color = c.muted)
                }
            }
        )
    }

    // Full-screen photo preview dialog
    viewingPhoto?.let { photo ->
        val fullBmp = remember(photo.fileName) {
            MediaStorage.loadBitmap(context, photo.fileName, 1400)
        }
        Dialog(onDismissRequest = { viewingPhoto = null }) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(c.bg2)
                    .border(1.dp, c.border, RoundedCornerShape(24.dp))
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (fullBmp != null) {
                    Image(
                        bitmap = fullBmp.asImageBitmap(),
                        contentDescription = "Photo preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = DateMath.formatTimestamp(photo.addedAt),
                    color = c.muted,
                    fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SinceButton(
                        text = "Delete",
                        danger = true,
                        compact = true,
                        onClick = {
                            onDeletePhoto(photo)
                            viewingPhoto = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                    SinceButton(
                        text = "Close",
                        compact = true,
                        onClick = { viewingPhoto = null },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private fun PrivacyConfig.summary(): String {
    val places = listOfNotNull(
        "the widget".takeIf { hideInWidget },
        "the lock screen".takeIf { hideOnLockScreen },
        "notifications".takeIf { hideInNotifications }
    )
    val list = if (places.size < 2) places.joinToString() else places.dropLast(1).joinToString() + " and " + places.last()
    return if (places.isEmpty()) "Not hidden anywhere. Choose where in Settings"
    else "Hidden from $list. Change this in Settings"
}

/** How chosen dates reach the lock screen: the widget where it works, or an ongoing notification. */
@Composable
private fun LockScreenOptions(notification: Boolean, onNotificationChange: (Boolean) -> Unit) {
    val c = SinceTheme.colors
    val context = LocalContext.current
    val widgetsLikely = remember { LockScreenUpdater.widgetsLikelySupported(context) }
    Text(
        text = if (widgetsLikely) {
            "If your lock screen supports widgets, add \u201cSince \u2013 Lock Screen\u201d from its widget settings. If you can\u2019t find it there, use the notification."
        } else {
            "Lock screen widgets usually aren\u2019t available on this version of Android. Use the notification instead."
        },
        color = c.muted,
        fontSize = 13.sp,
        lineHeight = 18.sp
    )
    Spacer(Modifier.height(8.dp))
    SinceSwitchRow(
        title = "Lock screen notification",
        subtitle = "A silent, ongoing counter for each chosen date",
        checked = notification,
        onCheckedChange = onNotificationChange
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FormScreen(
    existing: Moment?,
    onBack: () -> Unit,
    onSave: (title: String, date: String, icon: String, category: String, description: String) -> Unit,
    onToast: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val c = SinceTheme.colors
    val context = LocalContext.current

    var title by rememberSaveable(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var date by rememberSaveable(existing?.id) { mutableStateOf(existing?.date ?: "") }
    var icon by rememberSaveable(existing?.id) { mutableStateOf(existing?.icon ?: "⭐") }
    var category by rememberSaveable(existing?.id) { mutableStateOf(existing?.category ?: "") }
    var description by rememberSaveable(existing?.id) { mutableStateOf(existing?.description ?: "") }

    fun openDatePicker() {
        val cal = Calendar.getInstance()
        if (DateMath.validDate(date)) {
            val ymd = DateMath.parse(date)
            cal.set(ymd.y, ymd.m - 1, ymd.d)
        }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                date = Ymd(year, month + 1, day).toIso()
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 48.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SinceIconButton(label = "←", onClick = onBack)
            Text(
                text = if (existing != null) "Edit date" else "New date",
                fontFamily = FontFamily.Serif,
                fontSize = 24.sp,
                color = c.text
            )
            Spacer(Modifier.width(40.dp))
        }

        Spacer(Modifier.height(18.dp))
        Text("Title", color = c.muted, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = title,
            onValueChange = { if (it.length <= 60) title = it },
            placeholder = { Text("First day at university") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = sinceTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(14.dp))
        Text("Date", color = c.muted, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.card)
                .border(1.dp, c.border, RoundedCornerShape(14.dp))
                .clickable { openDatePicker() }
                .padding(horizontal = 14.dp, vertical = 15.dp)
        ) {
            Text(
                text = if (DateMath.validDate(date)) DateMath.formatDate(date) else "Pick a date",
                color = if (DateMath.validDate(date)) c.text else c.muted,
                fontSize = 15.sp
            )
        }

        Spacer(Modifier.height(14.dp))
        Text("Icon", color = c.muted, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = icon,
            onValueChange = { if (it.length <= 8) icon = it },
            singleLine = true,
            textStyle = TextStyle(fontSize = 22.sp, textAlign = TextAlign.Center),
            shape = RoundedCornerShape(14.dp),
            colors = sinceTextFieldColors(),
            modifier = Modifier.width(90.dp)
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            EMOJIS.forEach { emo ->
                val selected = icon == emo
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) c.accent.copy(alpha = 0.2f) else c.card)
                        .border(1.dp, if (selected) c.accent else c.border, RoundedCornerShape(12.dp))
                        .clickable { icon = emo }
                ) {
                    Text(text = emo, fontSize = 20.sp)
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("Category (optional)", color = c.muted, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CATEGORIES.forEach { cat ->
                Chip(
                    label = cat,
                    selected = category == cat,
                    onClick = { category = if (category == cat) "" else cat }
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("Description (optional)", color = c.muted, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = description,
            onValueChange = { if (it.length <= 2000) description = it },
            placeholder = { Text("What made this day matter?") },
            minLines = 4,
            shape = RoundedCornerShape(14.dp),
            colors = sinceTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(20.dp))
        SinceButton(
            text = "Save",
            primary = true,
            onClick = {
                val cleanTitle = title.trim()
                when {
                    cleanTitle.isEmpty() -> onToast("Add a title")
                    !DateMath.validDate(date) -> onToast("Pick a valid date")
                    else -> onSave(cleanTitle, date, icon.trim().ifEmpty { "⭐" }, category, description.trim())
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationScreen(
    moment: Moment,
    appLock: AppLockConfig,
    hiddenAsPrivate: Boolean,
    display: DisplayConfig,
    onSaveDefaults: (NotifConfig) -> Unit,
    onBack: () -> Unit,
    onRequestPermissions: () -> Unit,
    onSendTest: (title: String, body: String, hideDetails: Boolean) -> Unit,
    onHideDetailsChange: (Boolean) -> Unit,
    onSave: (NotifConfig) -> Unit
) {
    BackHandler(onBack = onBack)
    val c = SinceTheme.colors
    val context = LocalContext.current

    var frequency by rememberSaveable(moment.id) { mutableStateOf(moment.notif.frequency) }
    var time by rememberSaveable(moment.id) { mutableStateOf(moment.notif.time) }
    var everyText by rememberSaveable(moment.id) { mutableStateOf(moment.notif.everyDays.toString()) }
    var customMessage by rememberSaveable(moment.id) { mutableStateOf(moment.notif.customMessage) }
    var milestoneAlerts by rememberSaveable(moment.id) { mutableStateOf(moment.notif.milestoneAlerts) }
    var countdownAlert by rememberSaveable(moment.id) { mutableStateOf(moment.notif.countdownAlert) }
    var hideDetails by remember(appLock.hideNotifDetails) { mutableStateOf(appLock.hideNotifDetails) }

    val diff = remember(moment.date) { DateMath.calc(moment.date) }
    fun currentConfig() = moment.notif.copy(
        frequency = frequency,
        time = if (DateMath.validTime(time)) time else "08:00",
        everyDays = (everyText.toIntOrNull() ?: 30).coerceIn(1, 3650),
        customMessage = customMessage.trim(),
        milestoneAlerts = milestoneAlerts,
        countdownAlert = countdownAlert
    )
    val (previewTitleFull, previewBodyFull) = display.alertText(
        moment,
        message = currentConfig().resolvedMessage(display.subject(moment), maxOf(1, diff.totalDays)),
        generic = "You have a reminder"
    )

    val effectiveHide = hiddenAsPrivate || (appLock.enabled && hideDetails)
    val shownTitle = if (effectiveHide) "Since" else previewTitleFull
    val shownBody = if (effectiveHide) "You have a reminder" else previewBodyFull

    fun openTimePicker() {
        val (h, m) = DateMath.parseTime(time)
        TimePickerDialog(
            context,
            { _, hour, minute ->
                time = "%02d:%02d".format(Locale.US, hour, minute)
            },
            h,
            m,
            true
        ).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 48.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SinceIconButton(label = "←", onClick = onBack)
            Text(
                text = "Notifications",
                fontFamily = FontFamily.Serif,
                fontSize = 24.sp,
                color = c.text
            )
            Spacer(Modifier.width(40.dp))
        }
        Spacer(Modifier.height(4.dp))
        Text(text = moment.title, color = c.muted, fontSize = 14.sp)

        Spacer(Modifier.height(16.dp))

        // Live Notification Preview Mock-up
        SincePane(title = "Notification preview") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.bg2)
                    .border(1.dp, c.border, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(c.accent.copy(alpha = 0.2f))
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_stat_since),
                        contentDescription = "Since icon",
                        tint = c.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Since",
                            color = c.muted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = time,
                            color = c.muted,
                            fontSize = 11.sp
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = shownTitle,
                        color = c.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (shownBody.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = shownBody,
                            color = c.text.copy(alpha = 0.85f),
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            SinceButton(
                text = "Send test notification",
                compact = true,
                onClick = { onSendTest(previewTitleFull, previewBodyFull, effectiveHide) }
            )
        }

        Text("Frequency", color = c.muted, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NotifFrequency.entries.forEach { freq ->
                Chip(
                    label = freq.label,
                    selected = frequency == freq,
                    onClick = { frequency = freq }
                )
            }
        }

        if (frequency == NotifFrequency.CUSTOM) {
            Spacer(Modifier.height(14.dp))
            Text("Every how many days?", color = c.muted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = everyText,
                onValueChange = { value -> everyText = value.filter { it.isDigit() }.take(4) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                colors = sinceTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(14.dp))
        Text("Time", color = c.muted, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("08:00" to "Morning", "14:00" to "Afternoon", "19:00" to "Evening").forEach { (value, label) ->
                Chip(
                    label = label,
                    selected = time == value,
                    onClick = { time = value }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.card)
                .border(1.dp, c.border, RoundedCornerShape(14.dp))
                .clickable { openTimePicker() }
                .padding(horizontal = 14.dp, vertical = 15.dp)
        ) {
            Text(text = time, color = c.text, fontSize = 15.sp)
        }

        Spacer(Modifier.height(14.dp))
        Text("Custom message (optional)", color = c.muted, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = customMessage,
            onValueChange = { if (it.length <= 240) customMessage = it },
            placeholder = { Text("Use {days} and {title} placeholders") },
            minLines = 2,
            shape = RoundedCornerShape(14.dp),
            colors = sinceTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(14.dp))
        SincePane(title = "Alerts & Privacy") {
            SinceSwitchRow(
                title = "Milestone alerts",
                subtitle = "Notify at 100, 500, 1,000 days and any custom milestones",
                checked = milestoneAlerts,
                onCheckedChange = { milestoneAlerts = it }
            )
            if (diff.future) {
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = c.border)
                Spacer(Modifier.height(6.dp))
                SinceSwitchRow(
                    title = "Countdown alert",
                    subtitle = "Notify when the countdown reaches zero, at midnight as the day begins",
                    checked = countdownAlert,
                    onCheckedChange = { countdownAlert = it }
                )
            }
            if (appLock.enabled) {
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = c.border)
                Spacer(Modifier.height(6.dp))
                SinceSwitchRow(
                    title = "Hide details in notifications",
                    subtitle = "App lock is on — show a generic alert instead of the title & message",
                    checked = hideDetails,
                    onCheckedChange = {
                        hideDetails = it
                        onHideDetailsChange(it)
                    }
                )
            }
        }

        SinceButton(text = "Allow notifications", onClick = onRequestPermissions)
        Spacer(Modifier.height(10.dp))
        SinceButton(text = "Use these settings for new dates", onClick = { onSaveDefaults(currentConfig()) })
        Spacer(Modifier.height(10.dp))
        SinceButton(
            text = "Done",
            primary = true,
            onClick = { onSave(currentConfig()) }
        )
    }
}

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    appLock: AppLockConfig,
    canUseBiometric: Boolean,
    onThemeChange: (ThemeMode) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onToggleHideNotifDetails: (Boolean) -> Unit,
    lockScreenDates: List<Moment>,
    lockNotification: Boolean,
    onLockNotificationChange: (Boolean) -> Unit,
    onChangePin: () -> Unit,
    onSecurityQuestions: () -> Unit,
    privacy: PrivacyConfig,
    onPrivacyChange: (PrivacyConfig) -> Unit,
    display: DisplayConfig,
    onDisplayChange: (DisplayConfig) -> Unit,
    reminderDefaults: NotifConfig,
    onSaveSettingsFile: () -> Unit,
    onShareSettings: () -> Unit,
    onImportSettings: () -> Unit,
    onBack: () -> Unit,
    onCopyBackup: () -> Unit,
    onExportFile: () -> Unit,
    onImportFile: () -> Unit,
    onRestoreText: (String) -> Unit,
    updates: @Composable () -> Unit = {},
    debugTools: @Composable () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val c = SinceTheme.colors
    var pasteText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 48.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SinceIconButton(label = "←", onClick = onBack)
            Text(
                text = "Settings",
                fontFamily = FontFamily.Serif,
                fontSize = 24.sp,
                color = c.text
            )
            Spacer(Modifier.width(40.dp))
        }

        Spacer(Modifier.height(18.dp))

        SincePane(title = "App lock") {
            SinceSwitchRow(
                title = "Require lock to open Since",
                subtitle = "Protect your dates with a 4-digit PIN${if (canUseBiometric) " or fingerprint" else ""}",
                checked = appLock.enabled,
                onCheckedChange = onToggleAppLock
            )
            if (appLock.enabled) {
                if (canUseBiometric) {
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(color = c.border)
                    Spacer(Modifier.height(6.dp))
                    SinceSwitchRow(
                        title = "Use fingerprint / biometrics",
                        checked = appLock.useBiometric,
                        onCheckedChange = onToggleBiometric
                    )
                }
                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = c.border)
                Spacer(Modifier.height(6.dp))
                SinceSwitchRow(
                    title = "Hide details in notifications",
                    subtitle = "Also hides titles in widgets and on the lock screen",
                    checked = appLock.hideNotifDetails,
                    onCheckedChange = onToggleHideNotifDetails
                )
                Spacer(Modifier.height(10.dp))
                SinceButton(
                    text = if (appLock.hasPin) "Change 4-digit PIN" else "Set 4-digit PIN",
                    compact = true,
                    onClick = onChangePin
                )
                if (appLock.hasPin) {
                    Spacer(Modifier.height(8.dp))
                    SinceButton(
                        text = if (appLock.questions.isEmpty()) "Set security questions" else "Change security questions",
                        compact = true,
                        onClick = onSecurityQuestions
                    )
                    if (appLock.questions.isEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text("Lets you reset a forgotten PIN.", color = c.muted, fontSize = 12.sp)
                    }
                }
            }
        }

        SincePane(title = "Lock screen") {
            Text(
                text = if (lockScreenDates.isEmpty()) {
                    "No dates chosen. Open a date and turn on Show on lock screen."
                } else {
                    lockScreenDates.joinToString("\n") {
                        val hidden = it.isPrivate && privacy.hideOnLockScreen
                        "${it.icon} ${it.title}" + if (hidden) " (private, hidden)" else ""
                    }
                },
                color = c.text,
                fontSize = 14.sp,
                lineHeight = 22.sp
            )
            Spacer(Modifier.height(10.dp))
            LockScreenOptions(lockNotification, onLockNotificationChange)
        }

        val sample = remember(lockScreenDates) {
            lockScreenDates.firstOrNull()
                ?: Moment(title = "Trip to Rome", date = DateMath.dateAfterDays(DateMath.today().toIso(), -432).toIso(), icon = "✈️")
        }
        DisplayPanes(
            display = display,
            sample = sample,
            hideDetails = appLock.enabled && appLock.hideNotifDetails,
            onChange = onDisplayChange
        )

        SincePane(title = "Private dates") {
            Text(
                text = "Mark a date as private on its page. Choose where private dates are hidden.",
                color = c.muted,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
            Spacer(Modifier.height(8.dp))
            SinceSwitchRow(
                title = "Home screen widget",
                checked = privacy.hideInWidget,
                onCheckedChange = { onPrivacyChange(privacy.copy(hideInWidget = it)) }
            )
            SinceSwitchRow(
                title = "Lock screen",
                checked = privacy.hideOnLockScreen,
                onCheckedChange = { onPrivacyChange(privacy.copy(hideOnLockScreen = it)) }
            )
            SinceSwitchRow(
                title = "Notifications",
                subtitle = "Reminders still arrive, without the title or message",
                checked = privacy.hideInNotifications,
                onCheckedChange = { onPrivacyChange(privacy.copy(hideInNotifications = it)) }
            )
        }

        SincePane(title = "Share settings") {
            Text(
                text = "A file with your theme, sorting and reminder settings for new dates. It never contains your dates, PIN or security answers.",
                color = c.text,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "New dates start with: ${reminderDefaults.summary()}",
                color = c.muted,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SinceButton(text = "Share", compact = true, onClick = onShareSettings, modifier = Modifier.weight(1f))
                SinceButton(text = "Save file", compact = true, onClick = onSaveSettingsFile, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            SinceButton(text = "Import settings", compact = true, onClick = onImportSettings)
        }

        SincePane(title = "Export") {
            Text(
                text = "Save all dates, custom milestones, journal notes and settings as JSON. Photos are only included in the downloaded file, not in copied text.",
                color = c.text,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SinceButton(
                    text = "Copy backup",
                    compact = true,
                    onClick = onCopyBackup,
                    modifier = Modifier.weight(1f)
                )
                SinceButton(
                    text = "Download .json",
                    compact = true,
                    onClick = onExportFile,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        SincePane(title = "Restore") {
            Text(
                text = "Import a backup file or paste backup text below. Existing entries with the same id are updated.",
                color = c.text,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(10.dp))
            SinceButton(text = "Import .json", compact = true, onClick = onImportFile)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = pasteText,
                onValueChange = { pasteText = it },
                placeholder = { Text("Paste backup here") },
                minLines = 4,
                shape = RoundedCornerShape(14.dp),
                colors = sinceTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            SinceButton(
                text = "Restore text",
                primary = true,
                onClick = { onRestoreText(pasteText) }
            )
        }

        SincePane(title = "Theme") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    Chip(
                        label = mode.label,
                        selected = themeMode == mode,
                        onClick = { onThemeChange(mode) }
                    )
                }
            }
        }

        updates()
        debugTools()

        SincePane(title = "Privacy") {
            Text(
                text = "Your dates stay on this device. No account, no tracking. Since only goes online to check for updates.",
                color = c.text,
                fontSize = 14.sp
            )
        }

        SincePane(title = "Credits") {
            Text(text = "Made by Choaib Boufnar", color = c.text, fontSize = 14.sp)
        }
    }
}

@Composable
fun SinceToast(message: String?) {
    if (message == null) return
    val c = SinceTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(bottom = 100.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = CircleShape,
            color = c.bg2,
            border = BorderStroke(1.dp, c.border),
            shadowElevation = 6.dp
        ) {
            Text(
                text = message,
                color = c.text,
                fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }
    }
}
