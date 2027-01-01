package com.sattchittanand.yoga.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PersistableBundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.BatchInfo
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.codePointLength
import com.sattchittanand.yoga.limitedTo
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** The studio's name in Devanagari over its Latin spelling. */
@Composable
fun BrandHeader(modifier: Modifier = Modifier, large: Boolean = false) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(R.string.brand_devanagari),
            color = Palette.saffron,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = if (large) 22.sp else 15.sp, letterSpacing = 1.sp),
        )
        Text(
            stringResource(R.string.brand_latin),
            style = if (large) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleLarge,
            color = Palette.moss,
        )
    }
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, tint: Color = Palette.paper, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = tint),
        border = BorderStroke(1.dp, Palette.line),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
fun Label(text: String, color: Color = Palette.muted) {
    Text(text.uppercase(LocalConfiguration.current.locales[0]), style = MaterialTheme.typography.labelMedium, color = color)
}

@Composable
fun Pill(text: String, background: Color = Palette.mossLight, color: Color = Palette.moss) {
    Surface(color = background, shape = CircleShape) {
        Text(text, Modifier.padding(horizontal = 12.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, color = color)
    }
}

/** Errors a form shows beside its own field; any other error shows in a snackbar, on any tab. */
val FORM_ERRORS = setOf("bad_meet_link", "bad_group_link", "bad_group_code")

/** Whether data not here yet may still come. Out of reach, the call failed (error) or the screens show what was kept
 *  (shownFrom): no spinner for ever. */
fun mayStillCome(vm: AppViewModel) = vm.busy || vm.refreshing || vm.error == null && vm.shownFrom == null

/** What a screen shows until its data has come: a spinner while it loads; if it failed (the snackbar says why),
 *  "Try again". */
@Composable
fun Waiting(vm: AppViewModel, retry: () -> Unit, modifier: Modifier = Modifier.fillMaxSize()) {
    Column(modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally) {
        if (mayStillCome(vm)) {
            CircularProgressIndicator(color = Palette.moss)
            Text(stringResource(R.string.loading), color = Palette.muted)
        } else {
            Text(stringResource(R.string.not_loaded), textAlign = TextAlign.Center)
            Button(onClick = retry) { Text(stringResource(R.string.try_again)) }
        }
    }
}

/** A button's own words, or while its write is out ([saving]) a small spinner and "Saving…" ([what]; null for the
 *  spinner alone) in their place, in the room the words take, so nothing moves. */
@Composable
fun SavingLabel(text: String, saving: Boolean, what: String? = stringResource(R.string.saving)) {
    Box(contentAlignment = Alignment.Center) {
        Text(text, if (saving) Modifier.alpha(0f).clearAndSetSemantics { } else Modifier, textAlign = TextAlign.Center)
        if (saving) {
            Row(Modifier.matchParentSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(16.dp), color = LocalContentColor.current, strokeWidth = 2.dp)
                if (what != null) {
                    Spacer(Modifier.width(8.dp))
                    FitText(what, color = LocalContentColor.current)
                }
            }
        }
    }
}

/** A button for the lesser of a screen's actions, as wide as it is given room. */
@Composable
fun LesserButton(words: String, modifier: Modifier = Modifier.fillMaxWidth(), icon: ImageVector? = null, saving: Boolean = false, onClick: () -> Unit) {
    OutlinedButton({ if (!saving) onClick() }, modifier.heightIn(min = 48.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Palette.moss),
        border = BorderStroke(1.5.dp, Palette.moss.copy(alpha = 0.4f))) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
        }
        SavingLabel(words, saving)
    }
}

/** A stopwatch's time: "1:05". */
fun stopwatch(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)

/** Whether the phone's font is large (1.5 times or more): a row of fixed slots then gives each slot more room. */
@Composable
fun largeFont() = LocalDensity.current.fontScale >= 1.5f

/** One line that shrinks a little to fit its slot rather than break a word: for labels in fixed-width places. */
@Composable
fun FitText(text: String, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current, color: Color = LocalContentColor.current,
    textAlign: TextAlign = TextAlign.Start) {
    BasicText(text, modifier, style = style.copy(color = color, textAlign = textAlign), maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = if (style.fontSize.isSpecified) style.fontSize else 14.sp))
}

/** Words on as many lines as they need, a little smaller where a long one ("Paschimottanasana") would else break inside. */
@Composable
fun WholeWords(text: String, modifier: Modifier = Modifier, style: TextStyle = LocalTextStyle.current, color: Color = LocalContentColor.current,
    textAlign: TextAlign = TextAlign.Start) {
    BasicText(text, modifier, style = style.copy(color = color, textAlign = textAlign), autoSize = WordSize(style.fontSize))
}

/** The largest size up to [max] at which no line ends inside a word. */
private data class WordSize(val max: TextUnit) : TextAutoSize {
    override fun TextAutoSizeLayoutScope.getFontSize(constraints: Constraints, text: AnnotatedString): TextUnit {
        var size = max.value
        while (size > SMALLEST) {
            val laid = performLayout(constraints, text, size.sp)
            val broken = (0 until laid.lineCount - 1).any { line ->
                val end = laid.getLineEnd(line)
                end in 1 until text.length && text[end - 1].isLetter() && !text[end].isWhitespace()
            }
            if (!broken) break
            size -= 0.5f
        }
        return size.sp
    }

    private companion object {
        const val SMALLEST = 9f
    }
}

/** Options side by side, equal widths, at most one selected: the curricula, the food habits, the minutes before class.
 *  [perRow] to a row (all in one by default); two to a row with a large font. */
@Composable
fun Choices(labels: List<String>, selected: Int?, enabled: Boolean = true, perRow: Int = labels.size, saving: Int? = null, onPick: (Int) -> Unit) {
    val perRow = if (largeFont()) minOf(2, perRow) else perRow
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.indices.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { i ->
                    val on = selected == i
                    Surface(
                        onClick = { onPick(i) },
                        enabled = enabled,
                        shape = MaterialTheme.shapes.small,
                        color = if (on) Palette.moss else Color.Transparent,
                        border = BorderStroke(1.dp, if (on) Palette.moss else Palette.edge),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.Center) { // [saving]: a small spinner in the room the words take
                            FitText(labels[i], Modifier.padding(vertical = 10.dp, horizontal = 4.dp).alpha(if (saving == i) 0f else 1f),
                                MaterialTheme.typography.labelMedium, if (on) Color.White else Palette.ink, TextAlign.Center)
                            if (saving == i) CircularProgressIndicator(Modifier.size(16.dp), color = if (on) Color.White else Palette.moss, strokeWidth = 2.dp)
                        }
                    }
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** The batches to choose from, one under another, at most one [selected] (by its key): each with when it meets, on
 *  this phone's clock and, abroad, in India too ([batchTimeLines]), and with [about] its own words. However many the
 *  studio has, whatever their names. [saving]: the one whose choice is on its way, shown by a small spinner. */
@Composable
fun BatchChoices(batches: List<BatchInfo>, selected: String?, enabled: Boolean = true, about: Boolean = false, saving: String? = null,
    onPick: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        batches.forEach { batch ->
            val on = selected == batch.key
            Surface(
                onClick = { onPick(batch.key) },
                enabled = enabled,
                shape = MaterialTheme.shapes.small,
                color = if (on) Palette.moss else Color.Transparent,
                border = BorderStroke(1.dp, if (on) Palette.moss else Palette.edge),
                modifier = Modifier.fillMaxWidth().semantics { this.selected = on },
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(batch.name, style = MaterialTheme.typography.titleSmall, color = if (on) Color.White else Palette.ink)
                        batchTimeLines(batch).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = if (on) Color.White else Palette.ink) }
                        if (about && batch.about.isNotBlank()) {
                            Text(batch.about, style = MaterialTheme.typography.bodySmall, color = if (on) Palette.mossLight else Palette.muted)
                        }
                    }
                    if (saving == batch.key) CircularProgressIndicator(Modifier.size(16.dp), color = if (on) Color.White else Palette.moss, strokeWidth = 2.dp)
                }
            }
        }
    }
}

/** One number of [StatTiles]: its [value] and [label] under a mark, an [icon] or [faces]. [spoken]: for a screen reader, where
 *  the label alone does not say it all. [alarm]: in red. [open]: what a tap on it opens, if anything. */
data class Stat(val value: String, val label: String, val icon: ImageVector? = null, val faces: String? = null, val spoken: String? = null,
    val alarm: Boolean = false, val open: (() -> Unit)? = null)

/** Stat tiles side by side; one under another with a large font, so the labels keep whole words. */
@Composable
fun StatTiles(vararg stats: Stat) {
    if (largeFont()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { stats.forEach { StatTile(it, Modifier.fillMaxWidth()) } }
    } else {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) { stats.forEach { StatTile(it, Modifier.weight(1f).fillMaxHeight()) } }
    }
}

@Composable
private fun StatTile(stat: Stat, modifier: Modifier) {
    val color = if (stat.alarm) Palette.dangerDeep else Palette.moss
    val tap = stat.open?.let { Modifier.clickable(role = Role.Button, onClick = it) } ?: Modifier
    Surface(modifier.semantics(mergeDescendants = true) { }, color = if (stat.alarm) Palette.dangerLight else Palette.mossLight, shape = MaterialTheme.shapes.medium) {
        Column(tap.padding(horizontal = 6.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            stat.icon?.let { Icon(it, null, Modifier.size(22.dp), tint = color) }
            stat.faces?.let { Text(it, Modifier.clearAndSetSemantics { }, fontSize = 17.sp, lineHeight = 22.sp) }
            Text(stat.value, style = MaterialTheme.typography.headlineSmall, color = color)
            val spoken = stat.spoken
            WholeWords(stat.label, if (spoken == null) Modifier else Modifier.clearAndSetSemantics { contentDescription = spoken },
                MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), Palette.muted, TextAlign.Center)
        }
    }
}

// ---------- lists and their controls ----------

/** A row of a list, to tap: an icon, what it is, and its [value] as it stands, if it has one. */
@Composable
fun ListRow(icon: ImageVector, text: String, value: String = "", color: Color = Palette.moss, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, tint = color)
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (value.isNotEmpty()) Text(value, Modifier.widthIn(max = 130.dp), style = MaterialTheme.typography.bodyMedium, color = Palette.muted, textAlign = TextAlign.End)
        Chevron()
    }
}

/** The arrow at the end of what opens something. */
@Composable
fun Chevron() = Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Palette.muted)

/** A card of rows, a line between each two. */
@Composable
fun ListCard(vararg rows: (@Composable () -> Unit)?) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Palette.paper), border = BorderStroke(1.dp, Palette.line),
        shape = MaterialTheme.shapes.medium) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
            rows.filterNotNull().forEachIndexed { i, row ->
                if (i > 0) HorizontalDivider(color = Palette.line)
                row()
            }
        }
    }
}

/** A few views of one thing, side by side in one frame, one of them shown. */
@Composable
fun Segments(labels: List<String>, selected: Int, onPick: (Int) -> Unit) {
    Surface(shape = CircleShape, color = Palette.paper, border = BorderStroke(1.dp, Palette.edge), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.height(IntrinsicSize.Min).selectableGroup()) {
            labels.forEachIndexed { i, label ->
                val on = i == selected
                Box(Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp).background(if (on) Palette.moss else Color.Transparent)
                    .selectable(on, role = Role.Tab) { onPick(i) }.padding(horizontal = 6.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
                    WholeWords(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp, lineHeight = 20.sp), color = if (on) Color.White else Palette.ink,
                        textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** A field stands out from the page it is on. */
@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Palette.paper, focusedContainerColor = Palette.paper,
    disabledContainerColor = Color.Transparent, unfocusedBorderColor = Palette.edge)

/** A search, with a cross to empty it. */
@Composable
fun SearchField(query: String, onChange: (String) -> Unit, hint: String) {
    OutlinedTextField(
        query, onChange, Modifier.fillMaxWidth(), placeholder = { Text(hint) }, singleLine = true, shape = CircleShape,
        leadingIcon = { Icon(Icons.Filled.Search, null, tint = Palette.muted) },
        trailingIcon = if (query.isEmpty()) null else ({ IconButton(onClick = { onChange("") }) { Icon(Icons.Filled.Close, stringResource(R.string.search_clear)) } }),
        colors = fieldColors(),
    )
}

/** A sheet from the foot of the screen for one small matter, closed with [close], a tap outside or a pull down. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(title: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Palette.paper) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

/** How the app names the teacher, in the chosen language: from content/studio.json, never written into the strings. */
val LocalTeacher = staticCompositionLocalOf { "" }

val MOODS = listOf("😣", "😕", "😐", "🙂", "😄")

/** Five faces: a check-in that needs no reading. The selected face's word appears under it for those who read. */
@Composable
fun MoodPicker(selected: Int?, onPick: (Int) -> Unit) {
    val words = listOf(R.string.mood_1, R.string.mood_2, R.string.mood_3, R.string.mood_4, R.string.mood_5).map { stringResource(it) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        MOODS.forEachIndexed { i, face ->
            val mood = i + 1
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Surface(
                    onClick = { onPick(mood) },
                    shape = CircleShape,
                    color = if (selected == mood) Palette.saffronLight else Color.Transparent,
                    border = BorderStroke(if (selected == mood) 2.dp else 1.dp, if (selected == mood) Palette.saffron else Palette.line),
                    modifier = Modifier.size(56.dp).semantics { contentDescription = words[i] },
                ) {
                    Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(face, fontSize = 28.sp, textAlign = TextAlign.Center)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    if (selected == mood) words[i] else " ",
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.saffron,
                )
            }
        }
    }
}

@Composable
fun Dot(color: Color) {
    Surface(Modifier.size(8.dp), shape = CircleShape, color = color) {}
}

/** A horizontal bar from 0 to 1, for mood averages on the 1–5 scale. */
@Composable
fun Bar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(10.dp).background(Palette.line, CircleShape)) {
        if (fraction > 0f) Surface(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(10.dp), shape = CircleShape, color = color) {}
    }
}

// ---------- time ----------

@Composable
fun locale(): Locale = LocalConfiguration.current.locales[0]

/** India's time, the studio's. */
val IST: ZoneId = ZoneId.of("Asia/Kolkata")

/** A date or time pattern in the chosen language, its digits as that language writes them (Devanagari in Marathi, as
 *  the app's other numbers are). */
@Composable
fun dateFormat(pattern: String): DateTimeFormatter = locale().let { DateTimeFormatter.ofPattern(pattern, it).withDecimalStyle(DecimalStyle.of(it)) }

/** How many days [at] is from [now], both taken in [zone]: 0 the same day, 1 the next, -1 the one before. */
fun daysFromToday(at: Instant, now: Instant, zone: ZoneId): Long =
    ChronoUnit.DAYS.between(now.atZone(zone).toLocalDate(), at.atZone(zone).toLocalDate())

/** "Today", "Tomorrow" or "Mon 24 Nov" for a moment, on the student's own calendar (the phone's time zone): a class at
 *  7:00 in India on a Monday is "Today" on a Sunday evening in New York. [midSentence]: "today", "tomorrow". */
@Composable
fun dayLabel(at: Instant, midSentence: Boolean = false): String {
    val zone = ZoneId.systemDefault()
    return dayName(daysFromToday(at, Instant.now(), zone), at.atZone(zone).toLocalDate(), midSentence)
}

@Composable
private fun dayName(fromToday: Long, day: LocalDate, midSentence: Boolean): String = when (fromToday) {
    0L -> stringResource(if (midSentence) R.string.today_mid else R.string.today)
    1L -> stringResource(if (midSentence) R.string.tomorrow_mid else R.string.tomorrow)
    else -> dateFormat("EEE d MMM").format(day)
}

/** A moment's time of day where the phone is ([zone]) and, when that is not India's, in India too: ("7:30 PM",
 *  "8:00 AM IST"), or ("8:00 AM", null) in India. */
fun timeParts(at: Instant, zone: ZoneId, format: DateTimeFormatter): Pair<String, String?> {
    val local = format.format(at.atZone(zone))
    return local to if (zone.rules.getOffset(at) == IST.rules.getOffset(at)) null else "${format.format(at.atZone(IST))} IST"
}

/** "8:00 AM"; on a phone outside India, the class's India time too: "7:30 PM · 8:00 AM IST". */
@Composable
fun timeLabel(at: Instant): String = timeParts(at, ZoneId.systemDefault(), dateFormat("h:mm a")).toList().filterNotNull().joinToString(" · ")

/** The same on two lines, for a narrow column: "7:30 PM", then "8:00 AM IST". */
@Composable
fun timeLines(at: Instant): List<String> = timeParts(at, ZoneId.systemDefault(), dateFormat("h:mm a")).toList().filterNotNull()

/** The next class of each of a batch's days that has not started at [now], in the order of its days. A batch meets on
 *  its days at its time in India, so each of these is a moment. None for a batch with no days or no time. */
fun batchStarts(batch: BatchInfo, now: Instant): List<Instant> {
    val start = batch.start ?: return emptyList()
    val today = now.atZone(IST).toLocalDate()
    return batch.weekdays.map { day ->
        val date = today.with(TemporalAdjusters.nextOrSame(day))
        val at = date.atTime(start).atZone(IST).toInstant()
        if (at > now) at else date.plusWeeks(1).atTime(start).atZone(IST).toInstant()
    }
}

/** When a batch meets, where the phone is ([zone]) and, when that is not India's time, in India too: ("Mon, Wed, Fri
 *  5:30 PM", "Tue, Thu, Sat 7:00 AM IST") in California in winter, or ("Tue, Thu, Sat 7:00 AM", null) in India. India
 *  keeps no daylight saving time, so in summer the same class is at 6:30 PM in California: the days and time are those
 *  of each day's next class ([batchStarts]), and in the week the clocks change each day has its own ("Mon 5:30 PM; Wed,
 *  Fri 6:30 PM"). [dayFormat] names a day ("EEE") and [timeFormat] a time of day. Null for a batch with no days or no
 *  time. */
fun batchTimeParts(batch: BatchInfo, now: Instant, zone: ZoneId, dayFormat: DateTimeFormatter, timeFormat: DateTimeFormatter): Pair<String, String?>? {
    val starts = batchStarts(batch, now)
    if (starts.isEmpty()) return null
    fun words(where: ZoneId): String {
        val daysAt = LinkedHashMap<String, MutableList<String>>() // the days that share a time, named together
        starts.forEach { at -> at.atZone(where).let { daysAt.getOrPut(timeFormat.format(it)) { mutableListOf() }.add(dayFormat.format(it)) } }
        return daysAt.entries.joinToString("; ") { (time, days) -> "${days.joinToString(", ")} $time" }
    }
    val abroad = starts.any { zone.rules.getOffset(it) != IST.rules.getOffset(it) }
    return words(zone) to if (abroad) "${words(IST)} IST" else null
}

/** When a batch meets, on this phone's clock and, abroad, in India too, each on its own line; none when the batch has
 *  no days or no time. */
@Composable
fun batchTimeLines(batch: BatchInfo): List<String> =
    batchTimeParts(batch, Instant.now(), ZoneId.systemDefault(), dateFormat("EEE"), dateFormat("h:mm a"))?.toList()?.filterNotNull().orEmpty()

/** The same on one line: "Mon, Wed, Fri 5:30 PM · Tue, Thu, Sat 7:00 AM IST"; null when there is nothing to say. */
@Composable
fun batchTimeLabel(batch: BatchInfo): String? = batchTimeLines(batch).takeIf { it.isNotEmpty() }?.joinToString(" · ")

/** "6:25 AM" for a moment today on the student's own calendar, else with its day: "tomorrow 6:25 AM" in a sentence
 *  ([midSentence]), in India time too when the phone is elsewhere. */
@Composable
fun momentLabel(at: Instant, midSentence: Boolean = false): String =
    if (daysFromToday(at, Instant.now(), ZoneId.systemDefault()) == 0L) timeLabel(at) else "${dayLabel(at, midSentence)} ${timeLabel(at)}"

/** "2 d 5 h", "3 h 20 min", "18 min"; in Hindi "3 घंटे 20 मिनट", in Marathi "3 तास 20 मिनिटे" (the units come from
 *  the strings, singular or plural). A zero second part is left out: "2 d", not "2 d 0 h". */
@Composable
fun untilLabel(from: Instant, to: Instant): String {
    val d = Duration.between(from, to)
    @Composable fun unit(id: Int, n: Long) = pluralStringResource(id, n.toInt(), n.toInt())
    fun pair(big: String, small: String?) = if (small == null) big else "$big $small"
    val days = d.toDays()
    val hours = d.toHours()
    val minutes = d.toMinutes() % 60
    return when {
        days >= 1 -> pair(unit(R.plurals.until_days, days), (hours % 24).takeIf { it > 0 }?.let { unit(R.plurals.until_hours, it) })
        hours >= 1 -> pair(unit(R.plurals.until_hours, hours), minutes.takeIf { it > 0 }?.let { unit(R.plurals.until_minutes, it) })
        else -> unit(R.plurals.until_minutes, d.toMinutes().coerceAtLeast(1))
    }
}

// ---------- leaving the app ----------

/** Hands [text] to Android's share sheet: the class's group on WhatsApp, an SMS, an e-mail, wherever the teacher
 *  chooses. */
fun shareText(context: Context, text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null))
}

/** Puts a password on the clipboard, marked so that the phone does not show it. */
fun copyPassword(context: Context, password: String) {
    val clip = ClipData.newPlainText(null, password)
    clip.description.extras = PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}

/** Opens a call's or a group's link in its app, or the browser. */
fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
    }
}

/** A field the server named in a refused input ([com.sattchittanand.yoga.problemCode]), as the message names it. */
private val FIELDS = mapOf(
    "name" to R.string.name, "age" to R.string.age, "height_cm" to R.string.height_cm, "weight_kg" to R.string.weight_kg,
    "password" to R.string.field_password, "new_password" to R.string.field_password, "current_password" to R.string.field_password,
    "meals" to R.string.field_meals, "pain_note" to R.string.field_pain_note, "note" to R.string.field_note,
    "duration_min" to R.string.length, "time" to R.string.starts_india, "body_parts" to R.string.body_parts, "benefits" to R.string.benefits,
    "cautions" to R.string.cautions,
)

@Composable
fun errorText(code: String): String {
    val problem = code.split(':')
    if (problem.size > 1) { // a check the server refused: "too_long:pain_note:600"
        val field = stringResource(FIELDS[problem[1]] ?: R.string.field_text)
        return when (problem[0]) {
            "too_long" -> stringResource(R.string.err_field_too_long, field, problem.getOrNull(2)?.toIntOrNull() ?: 0)
            "range" -> stringResource(R.string.err_field_range, field)
            else -> stringResource(R.string.err_field_invalid, field)
        }
    }
    return stringResource(
        when (code) {
            "bad_phone" -> R.string.err_bad_phone
            "bad_login" -> R.string.err_bad_login
            "phone_taken" -> R.string.err_phone_taken
            "bad_group_code" -> R.string.err_bad_group_code
            "bad_teacher_code" -> R.string.err_bad_teacher_code
            "bad_meet_link" -> R.string.err_bad_meet_link
            "bad_group_link" -> R.string.err_bad_group_link
            "bad_password" -> R.string.err_bad_password
            "network" -> R.string.err_network
            "server", "unknown", "Internal Server Error" -> R.string.err_server
            "short_password" -> R.string.err_short_password
            "pending" -> R.string.err_pending
            "busy" -> R.string.err_busy
            "too_many_attempts" -> R.string.err_too_many_attempts
            "teacher_exists" -> R.string.err_teacher_exists
            "checkin_closed" -> R.string.err_checkin_closed
            "after_closed" -> R.string.err_after_closed
            "faces_closed" -> R.string.err_faces_closed
            "already_said" -> R.string.err_already_said
            "other_batch" -> R.string.err_other_batch
            "needs_batch" -> R.string.err_needs_batch
            "no_batch" -> R.string.err_no_batch
            "no_tag" -> R.string.err_no_tag
            "no_link" -> R.string.err_no_link
            "nothing_said" -> R.string.err_nothing_said
            "empty_note" -> R.string.err_empty_note
            "unknown_item" -> R.string.err_unknown_item
            "no_item" -> R.string.err_no_item
            "last_batch" -> R.string.err_last_batch
            "batch_has_students" -> R.string.err_batch_has_students
            "empty_name" -> R.string.err_empty_name
            "gave_up" -> R.string.err_gave_up
            "bad_time" -> R.string.err_bad_time
            "class_past" -> R.string.err_class_past
            "class_overlap" -> R.string.err_class_overlap
            "class_answered" -> R.string.err_class_answered
            "sequence_closed" -> R.string.err_sequence_closed
            "drive_full" -> R.string.err_drive_full
            "drive_failed" -> R.string.err_drive_failed
            "clip_not_arrived", "clip_expired" -> R.string.err_clip_not_arrived
            "clip_unreadable" -> R.string.err_clip_unreadable
            "clip_gone", "no_clip" -> R.string.err_clip_gone
            "bad_photo" -> R.string.err_bad_photo
            else -> R.string.err_generic
        },
        LocalTeacher.current, // for the messages that name the teacher
    )
}

/** A text field that stops at [limit] code points, where the server stops (so a long note is never refused), and
 *  shows the count once it is near. */
@Composable
fun LimitedField(
    value: String,
    onChange: (String) -> Unit,
    limit: Int,
    modifier: Modifier = Modifier.fillMaxWidth(),
    label: @Composable (() -> Unit)? = null,
    placeholder: @Composable (() -> Unit)? = null,
    minLines: Int = 1,
    maxLines: Int = Int.MAX_VALUE,
) {
    val count = value.codePointLength()
    val near = count * 5 >= limit * 4 // from four fifths of the way
    OutlinedTextField(
        value, { onChange(it.limitedTo(limit)) }, modifier = modifier, label = label, placeholder = placeholder, minLines = minLines, maxLines = maxLines,
        supportingText = if (near) ({ Text("$count / $limit", Modifier.fillMaxWidth(), textAlign = TextAlign.End) }) else null,
        shape = MaterialTheme.shapes.small, colors = fieldColors(),
    )
}

/** A sub-screen's title with an arrow back, so leaving it never depends on the phone's Back alone. [trailing]: what else
 *  the screen offers, at the end of the line. */
@Composable
fun BackHeader(title: String, back: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.offset(x = (-12).dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Palette.moss) }
        Text(title, Modifier.weight(1f).padding(start = 2.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        trailing()
    }
}
