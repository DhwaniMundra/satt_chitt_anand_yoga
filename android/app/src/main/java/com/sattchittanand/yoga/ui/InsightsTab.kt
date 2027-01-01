package com.sattchittanand.yoga.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.ChartDay
import com.sattchittanand.yoga.ClassSession
import com.sattchittanand.yoga.Insights
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.chartLines
import com.sattchittanand.yoga.chartWeeks
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle as DayStyle
import kotlin.math.roundToInt

/** Where the teacher lands: who waits for a batch, the last two weeks in three numbers and a chart, and the day's classes.
 *  What stands behind the numbers, and what students wrote, each opens on a page. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsTab(vm: AppViewModel, pages: Pages, openStudents: () -> Unit) {
    val home = vm.teacherHome ?: return Waiting(vm, vm::refresh)
    val now = rememberNow()
    LaunchedEffect(Unit) { if (vm.insights == null && !vm.busy) vm.loadInsights() }
    // No stretch at the page's ends: pulled down in quick succession it can stay stretched, and then takes the next tap.
    PullToRefreshBox(isRefreshing = vm.pulling, onRefresh = { vm.refresh(pulled = true) }, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState(), overscrollEffect = null).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            TabHeader(stringResource(R.string.tab_insights), stringResource(R.string.two_weeks)) {
                RoundButton(Icons.Filled.Settings, stringResource(R.string.settings)) { pages.open(What.SETTINGS) }
            }
            if (home.pendingStudents > 0) {
                TapCard(openStudents, tint = Palette.saffronLight) {
                    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { ProfilePhoto(null, 40.dp) }
                    Text(pluralStringResource(R.plurals.students_waiting, home.pendingStudents, home.pendingStudents), Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge)
                    Chevron()
                }
            }
            val insights = vm.insights
            if (insights == null) Waiting(vm, vm::loadInsights, Modifier.fillMaxWidth().heightIn(min = 300.dp))
            else {
                Numbers(insights, pages, openStudents)
                EachDay(insights)
            }
            DaysClasses(vm, home.classes, now, pages)
            ListCard(
                { ListRow(Icons.Filled.Mood, stringResource(R.string.classes_went)) { pages.open(What.CLASSES) } },
                { ListRow(Icons.Filled.NoteAlt, stringResource(R.string.memory_title), vm.sharedCount.takeIf { it > 0 }?.let { "%d".format(locale(), it) }.orEmpty()) { pages.open(What.NOTES) } },
                { ListRow(Icons.Filled.Feedback, stringResource(R.string.students_wrote)) { pages.open(What.FEEDBACK) } },
            )
        }
    }
}

/** A change of mood as it is written: "+1.1". */
@Composable
private fun lift(change: Double?) = change?.let { String.format(locale(), "%+.1f", it) } ?: "–"

@Composable
private fun Numbers(data: Insights, pages: Pages, openStudents: () -> Unit) {
    val strains = data.strains.orEmpty().size
    StatTiles(
        Stat("%d".format(locale(), data.approved), stringResource(R.string.students_title), Icons.Filled.Groups, open = openStudents),
        Stat(lift(data.moodChange), stringResource(R.string.mood_lift), faces = "😐 → 🙂",
            spoken = stringResource(R.string.mood_lift) + ", " + pluralStringResource(R.plurals.mood_from, data.moodPairs, data.moodPairs), open = { pages.open(What.CLASSES) }),
        Stat("%d".format(locale(), strains), stringResource(R.string.mark_strain), Icons.Filled.Healing, alarm = strains > 0, open = { pages.open(What.STRAINS) }),
    )
}

// ---------- the students in class each day ----------

/** How many students came to class each day, last week and this. */
@Composable
private fun EachDay(data: Insights) {
    val weeks = remember(data) { chartWeeks(data.days.orEmpty()) }
    SectionCard {
        PartTitle(stringResource(R.string.each_day))
        if (weeks.isEmpty()) Text(stringResource(R.string.nobody_came), style = MaterialTheme.typography.bodyMedium, color = Palette.muted) else DayChart(weeks)
    }
}

/** A bar for each day under its letter, the weeks apart. The fullest day and the latest carry their numbers, and so does a
 *  day that is tapped. */
@Composable
private fun DayChart(weeks: List<List<ChartDay>>) {
    val days = weeks.flatten()
    val most = days.maxOf { it.joined ?: 0 }
    val lines = chartLines(most)
    var tapped by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val labelled = setOfNotNull(days.first { it.joined == most }.date, days.last { it.joined != null }.takeIf { it.joined != 0 }?.date, tapped)
    val locale = locale()
    val names = listOf(stringResource(R.string.last_week), stringResource(R.string.this_week))
    val full = dateFormat("EEEE d MMMM")
    val spoken = days.filter { it.joined != null }.joinToString(". ") { "${full.format(it.date)}: ${it.joined}" }
    val measurer = rememberTextMeasurer()
    val small = MaterialTheme.typography.labelMedium.copy(color = Palette.muted, letterSpacing = 0.sp)
    val strong = small.copy(color = Palette.ink, fontWeight = FontWeight.SemiBold)
    val height = with(LocalDensity.current) { (96.dp + small.lineHeight.toDp() * 3 + 12.dp) }
    val slots = days.size + 0.5f // half a slot between the weeks
    fun slotAt(i: Int) = i + if (i >= weeks[0].size) 0.5f else 0f
    Canvas(Modifier.fillMaxWidth().height(height).semantics { contentDescription = spoken }.pointerInput(days) {
        detectTapGestures { at ->
            val left = 28.dp.toPx()
            val slot = (size.width - left) / slots
            val day = days.indices.minBy { kotlin.math.abs(left + (slotAt(it) + 0.5f) * slot - at.x) }
            tapped = days[day].takeIf { it.joined != null && it.date != tapped }?.date
        }
    }) {
        val line = small.lineHeight.toPx()
        val left = 28.dp.toPx()
        val top = line + 4.dp.toPx()
        val base = size.height - 2 * line - 8.dp.toPx()
        val slot = (size.width - left) / slots
        val bar = minOf(slot - 2.dp.toPx(), 20.dp.toPx())
        fun y(value: Int) = base - (base - top) * value / lines.last()
        fun words(text: String, style: TextStyle, x: Float, y: Float) = measurer.measure(text, style, maxLines = 1).let { drawText(it, topLeft = Offset(x - it.size.width / 2f, y)) }
        lines.forEach { value ->
            drawLine(Palette.line, Offset(left, y(value)), Offset(size.width, y(value)), 1.dp.toPx())
            measurer.measure(String.format(locale, "%d", value), small).let { drawText(it, topLeft = Offset(left - 8.dp.toPx() - it.size.width, y(value) - it.size.height / 2f)) }
        }
        days.forEachIndexed { i, day ->
            val middle = left + (slotAt(i) + 0.5f) * slot
            val joined = day.joined ?: 0
            if (joined > 0) {
                val round = CornerRadius(4.dp.toPx())
                drawPath(Path().apply { addRoundRect(RoundRect(Rect(middle - bar / 2, y(joined), middle + bar / 2, base), round, round)) }, Palette.moss)
            }
            if (day.date in labelled) words(String.format(locale, "%d", joined), strong, middle, y(joined) - line - 1.dp.toPx())
            words(day.date.dayOfWeek.getDisplayName(DayStyle.NARROW, locale), small, middle, base + 4.dp.toPx())
        }
        drawLine(Palette.muted, Offset(left, base), Offset(size.width, base), 1.dp.toPx())
        weeks.forEachIndexed { w, week ->
            val first = slotAt(if (w == 0) 0 else weeks[0].size)
            words(names[w], small, left + (first + week.size / 2f) * slot, base + line + 6.dp.toPx())
        }
    }
}

// ---------- the day's classes ----------

/** The classes of today and, once today's are over, of the next day, each on a small card. */
@Composable
private fun DaysClasses(vm: AppViewModel, classes: List<ClassSession>, now: Instant, pages: Pages) {
    val zone = ZoneId.systemDefault()
    if (classes.isEmpty()) return Hint(Icons.Filled.Person, stringResource(R.string.no_classes))
    val next = classes.firstOrNull { it.endsAt > now }
    classes.groupBy { daysFromToday(it.startsAt, now, zone) }.forEach { (day, those) ->
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PartTitle(if (day == 0L) stringResource(R.string.todays_classes) else stringResource(R.string.classes_on, dayLabel(those.first().startsAt, midSentence = true)))
            those.forEach { s -> ClassCard(vm, s, now, share = s.id == next?.id && s.hasLink) { pages.open(What.CLASS, s.id) } }
        }
    }
}

/** How a class stands: over, under way, or beginning within the hour. */
@Composable
fun ClassChip(s: ClassSession, now: Instant) {
    when {
        s.endsAt <= now -> Surface(color = Palette.mossLight, contentColor = Palette.moss, shape = CircleShape) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Filled.Check, null, Modifier.size(15.dp))
                Text(stringResource(R.string.class_done), style = MaterialTheme.typography.labelMedium)
            }
        }
        s.startsAt <= now -> Pill(stringResource(R.string.live_now), Palette.rust, Color.White)
        s.startsAt <= now.plusSeconds(3600) -> Pill(stringResource(R.string.in_time, untilLabel(now, s.startsAt)), Palette.rust, Color.White)
    }
}

/** A class in a line or two: when, whose, who has come. The next one with a link can be shared from here, in one tap. */
@Composable
private fun ClassCard(vm: AppViewModel, s: ClassSession, now: Instant, share: Boolean, open: () -> Unit) {
    val context = LocalContext.current
    val over = s.endsAt <= now
    TapCard(open) {
        Column(Modifier.widthIn(min = 62.dp)) {
            val at = s.startsAt.atZone(ZoneId.systemDefault())
            Text(dateFormat("h:mm").format(at), style = MaterialTheme.typography.titleMedium)
            Text(dateFormat("a").format(at), style = MaterialTheme.typography.labelMedium, color = Palette.muted)
            timeLines(s.startsAt).drop(1).forEach { Text(it, style = MaterialTheme.typography.labelMedium, color = Palette.muted) }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(s.batch.name, style = MaterialTheme.typography.titleMedium)
            when {
                over -> Text(pluralStringResource(R.plurals.joined_count, s.joined, s.joined), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                !s.hasLink -> Text(stringResource(R.string.no_link_yet), style = MaterialTheme.typography.bodyMedium, color = Palette.rust)
                s.joined > 0 -> Text(pluralStringResource(R.plurals.checked_in_count, s.joined, s.joined), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                else -> Text(stringResource(R.string.minutes, s.minutes), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
            }
            if (largeFont()) ClassChip(s, now)
        }
        if (!largeFont()) ClassChip(s, now)
        if (share) ShareButton(vm.saving("share:${s.id}"), stringResource(R.string.share_class, s.batch.name)) { vm.shareSession(s.id) { shareText(context, it) } }
        else Chevron()
    }
}

@Composable
private fun ShareButton(sharing: Boolean, words: String, share: () -> Unit) {
    Surface(onClick = { if (!sharing) share() }, shape = CircleShape, color = Palette.saffron, contentColor = Color.White, modifier = Modifier.size(48.dp)) {
        Box(contentAlignment = Alignment.Center) {
            if (sharing) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp) else Icon(Icons.Filled.Share, words)
        }
    }
}

// ---------- what opens from Insights ----------

/** Every strain or pain of the last two weeks, the newest first: who, in which pose, when, and their note. */
@Composable
fun StrainsPage(vm: AppViewModel, pages: Pages) {
    OpenedPage(stringResource(R.string.mark_strain), pages::back) {
        Text(stringResource(R.string.two_weeks), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        val data = vm.insights ?: return@OpenedPage Waiting(vm, vm::loadInsights, Modifier.fillMaxWidth())
        val strains = data.strains.orEmpty()
        if (strains.isEmpty()) Text(stringResource(R.string.no_strain))
        strains.forEach { s ->
            TapCard({ pages.open(What.STUDENT, s.studentId) }) {
                PosePicture(s.item, Modifier.size(56.dp), background = Palette.dangerLight)
                Column(Modifier.weight(1f)) {
                    Text(s.name, style = MaterialTheme.typography.titleMedium)
                    Text("${vm.curricula?.library?.get(s.item)?.short(vm.prefs.lang) ?: s.item} · ${dayLabel(s.at)}", style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                    s.note?.let { Text("“$it”", style = MaterialTheme.typography.bodyLarge) }
                }
                Chevron()
            }
        }
    }
}

/** Each class of the last two weeks that someone came to, with the moods before and after it; a tap opens how it went. */
@Composable
fun ClassesWentPage(vm: AppViewModel, pages: Pages) {
    OpenedPage(stringResource(R.string.classes_went), pages::back) {
        val data = vm.insights ?: return@OpenedPage Waiting(vm, vm::loadInsights, Modifier.fillMaxWidth())
        if (data.moodPairs > 0) Text("${stringResource(R.string.mood_lift)} ${lift(data.moodChange)}, ${pluralStringResource(R.plurals.mood_from, data.moodPairs, data.moodPairs)}",
            style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        val held = data.sessions.filter { it.joined > 0 }
        if (held.isEmpty()) Text(stringResource(R.string.no_data))
        held.forEach { s ->
            TapCard({ pages.open(What.REVIEW, s.id) }) {
                Column(Modifier.weight(1f)) {
                    Text(s.className, style = MaterialTheme.typography.titleMedium)
                    Text("${dayLabel(s.startsAt)} · ${timeLabel(s.startsAt)}", style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                    Text(stringResource(R.string.mood_before_after, mood(s.moodBefore), mood(s.moodAfter)), style = MaterialTheme.typography.bodyMedium)
                }
                Pill(pluralStringResource(R.plurals.joined_count, s.joined, s.joined))
                Chevron()
            }
        }
    }
}

/** An average mood as its face and number: "🙂 4.2". */
@Composable
private fun mood(average: Double?) = average?.let { MOODS[(it.roundToInt() - 1).coerceIn(0, 4)] + String.format(locale(), " %.1f", it) } ?: "–"

/** The health notes students chose to share, newest first. */
@Composable
fun SharedNotesPage(vm: AppViewModel, pages: Pages) {
    OpenedPage(stringResource(R.string.memory_title), pages::back) {
        if (vm.sharedNotes.isEmpty()) {
            if (vm.busy || vm.error != null) Waiting(vm, vm::loadStudents, Modifier.fillMaxWidth()) else Text(stringResource(R.string.nothing_written))
        }
        vm.sharedNotes.forEach { n ->
            val student = vm.students.firstOrNull { it.user.id == n.studentId }
            TapCard({ student?.let { pages.open(What.STUDENT, it.user.id) } }) {
                ProfilePhoto(student?.let { vm.photos.of(it.user) }, 44.dp)
                Column(Modifier.weight(1f)) {
                    Text("“${n.text}”", style = MaterialTheme.typography.bodyLarge)
                    Text("${n.student} · ${dayLabel(n.sharedAt)}", style = MaterialTheme.typography.labelMedium, color = Palette.muted)
                }
                if (student != null) Chevron()
            }
        }
    }
}

/** What students wrote about the app and the classes. */
@Composable
fun FeedbackPage(vm: AppViewModel, back: () -> Unit) {
    OpenedPage(stringResource(R.string.students_wrote), back) {
        val data = vm.insights ?: return@OpenedPage Waiting(vm, vm::loadInsights, Modifier.fillMaxWidth())
        if (data.feedback.isEmpty()) Text(stringResource(R.string.nothing_written))
        data.feedback.forEach { f ->
            SectionCard {
                Text("“${f.text}”", style = MaterialTheme.typography.bodyLarge)
                Text(f.name, style = MaterialTheme.typography.labelMedium, color = Palette.muted)
            }
        }
    }
}

/** The teacher's own settings. */
@Composable
fun SettingsPage(vm: AppViewModel, pages: Pages, onLanguage: (String) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    OpenedPage(stringResource(R.string.settings), pages::back) {
        ListCard(
            { ListRow(Icons.Filled.Language, stringResource(R.string.language), LANGUAGES.firstOrNull { it.first == vm.prefs.lang }?.second.orEmpty()) { choosing = true } },
            { ListRow(Icons.Filled.Key, stringResource(R.string.change_password)) { pages.open(What.PASSWORD) } },
            { ListRow(Icons.AutoMirrored.Filled.Logout, stringResource(R.string.logout), onClick = vm::logout) },
        )
    }
    if (choosing) Sheet(stringResource(R.string.language), { choosing = false }) { LanguageChips(vm.prefs.lang) { choosing = false; onLanguage(it) } }
}
