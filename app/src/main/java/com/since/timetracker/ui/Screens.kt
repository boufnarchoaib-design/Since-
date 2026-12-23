package com.since.timetracker.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import com.since.timetracker.data.CATEGORIES
import com.since.timetracker.data.DateMath
import com.since.timetracker.data.EMOJIS
import com.since.timetracker.data.Moment
import com.since.timetracker.data.NotifConfig
import com.since.timetracker.data.NotifFrequency
import com.since.timetracker.data.SortMode
import com.since.timetracker.data.ThemeMode
import com.since.timetracker.data.Ymd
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

@Composable
private fun SinceIconButton(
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
private fun SincePane(
    title: String,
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
        Text(
            text = title.uppercase(Locale.getDefault()),
            color = c.muted,
            fontSize = 11.sp,
            letterSpacing = 1.4.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        content()
    }
}

@Composable
private fun SinceButton(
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
                primary -> Color(0xFF0A0A0C)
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
private fun sinceTextFieldColors() = OutlinedTextFieldDefaults.colors(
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
private fun Chip(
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
    var query by remember { mutableStateOf("") }
    var activeCategory by remember { mutableStateOf("") }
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
            Text("+", color = Color(0xFF0A0A0C), fontSize = 30.sp, fontWeight = FontWeight.Light)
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
        if (moment.pinned) {
            Text(
                text = "📌",
                fontSize = 11.sp,
                modifier = Modifier.align(Alignment.TopEnd)
            )
        }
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
                Text(
                    text = moment.title,
                    color = c.text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
    onBack: () -> Unit,
    onShare: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onOpenNotifications: () -> Unit,
    onDelete: () -> Unit
) {
    BackHandler(onBack = onBack)
    val c = SinceTheme.colors
    var secondTick by remember { mutableIntStateOf(0) }
    var confirmDelete by remember(moment.id) { mutableStateOf(false) }

    LaunchedEffect(moment.id) {
        while (true) {
            delay(1000L)
            secondTick++
        }
    }

    val diff = remember(moment.date, secondTick / 60) { DateMath.calc(moment.date) }
    val clockText = remember(diff.future, secondTick) { DateMath.liveClockText(diff.future) }
    val ann = remember(moment.date, secondTick / 60) { DateMath.nextAnniversary(moment.date) }
    val milestones = remember(moment.date, secondTick / 60) { DateMath.milestones(moment.date) }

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
                SinceIconButton(label = "↗", onClick = onShare)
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
            Text(
                text = DateMath.headText(diff),
                color = c.muted,
                fontSize = 15.sp
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = DateMath.formatNumber(diff.totalDays),
                fontSize = 68.sp,
                fontWeight = FontWeight.ExtraLight,
                letterSpacing = (-2).sp,
                style = TextStyle(
                    brush = Brush.linearGradient(listOf(c.accent, c.accent2)),
                    fontFeatureSettings = "tnum"
                )
            )
            Text(
                text = clockText,
                color = c.muted,
                fontSize = 14.sp,
                letterSpacing = 2.sp,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }

        Spacer(Modifier.height(22.dp))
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

        Spacer(Modifier.height(20.dp))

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

        SincePane(title = "Upcoming milestones") {
            milestones.forEachIndexed { idx, m ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${DateMath.formatNumber(m.days)} days",
                        color = c.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = "${DateMath.formatDate(m.date)} · ${if (m.daysLeft == 0) "Today 🎉" else "in ${DateMath.plural(m.daysLeft, "day")}"}",
                        color = c.muted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.End
                    )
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

    var title by remember(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var date by remember(existing?.id) { mutableStateOf(existing?.date ?: "") }
    var icon by remember(existing?.id) { mutableStateOf(existing?.icon ?: "⭐") }
    var category by remember(existing?.id) { mutableStateOf(existing?.category ?: "") }
    var description by remember(existing?.id) { mutableStateOf(existing?.description ?: "") }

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
        ).apply {
            datePicker.maxDate = System.currentTimeMillis()
        }.show()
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
    onBack: () -> Unit,
    onRequestPermissions: () -> Unit,
    onSave: (NotifConfig) -> Unit
) {
    BackHandler(onBack = onBack)
    val c = SinceTheme.colors
    val context = LocalContext.current

    var frequency by remember(moment.id) { mutableStateOf(moment.notif.frequency) }
    var time by remember(moment.id) { mutableStateOf(moment.notif.time) }
    var everyText by remember(moment.id) { mutableStateOf(moment.notif.everyDays.toString()) }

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

        Spacer(Modifier.height(18.dp))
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

        Spacer(Modifier.height(18.dp))
        SincePane(title = "How reminders work here") {
            Text(
                text = "Weekly fires on the weekday of your date, monthly on its day of the month, custom every N days. Reminders are scheduled with Android system alarms, so they arrive even when the app is closed.",
                color = c.text,
                fontSize = 14.sp,
                lineHeight = 21.sp
            )
        }

        SinceButton(text = "Allow notifications", onClick = onRequestPermissions)
        Spacer(Modifier.height(10.dp))
        SinceButton(
            text = "Done",
            primary = true,
            onClick = {
                val every = (everyText.toIntOrNull() ?: 30).coerceIn(1, 3650)
                val safeTime = if (DateMath.validTime(time)) time else "08:00"
                onSave(NotifConfig(frequency = frequency, time = safeTime, everyDays = every))
            }
        )
    }
}

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    onBack: () -> Unit,
    onCopyBackup: () -> Unit,
    onExportFile: () -> Unit,
    onImportFile: () -> Unit,
    onRestoreText: (String) -> Unit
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
                text = "Backup",
                fontFamily = FontFamily.Serif,
                fontSize = 24.sp,
                color = c.text
            )
            Spacer(Modifier.width(40.dp))
        }

        Spacer(Modifier.height(18.dp))
        SincePane(title = "Export") {
            Text(
                text = "Save all entries as a JSON file or copy them as text.",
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

        SincePane(title = "Privacy") {
            Text(
                text = "Everything stays on this device. No account, no tracking.",
                color = c.text,
                fontSize = 14.sp
            )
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
