package com.sattchittanand.yoga.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.PracticeDay
import com.sattchittanand.yoga.PracticeMonth
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.monthsToShow
import com.sattchittanand.yoga.practiceDays
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** The student's month on their own calendar: the days they came to class, practised on their own, or felt strain or
 *  pain, and a line that adds them up. A tap on such a day opens what was done under the grid; another closes it. It
 *  shows only what was done: a day without a mark says nothing. */
@Composable
fun MonthCard(vm: AppViewModel) {
    val zone = ZoneId.systemDefault()
    val now = Instant.now()
    val today = now.atZone(zone).toLocalDate()
    val months = monthsToShow(now, zone)
    var chosen by rememberSaveable { mutableStateOf<YearMonth?>(null) }
    var opened by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val shown = PracticeMonth((chosen ?: months.endInclusive).coerceIn(months), practiceDays(vm.practice, vm.soloSessions, zone))
    fun turn(by: Long) {
        chosen = shown.month.plusMonths(by)
        opened = null
    }
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { turn(-1) }, enabled = shown.month > months.start) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_month))
            }
            Text(dateFormat("MMMM yyyy").format(shown.month), Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            IconButton(onClick = { turn(1) }, enabled = shown.month < months.endInclusive) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_month))
            }
        }
        MonthLine(vm, shown)
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.clearAndSetSemantics { }) { // each day says its weekday itself
                DayOfWeek.entries.forEach {
                    FitText(dateFormat("EEEEE").format(it), Modifier.weight(1f), MaterialTheme.typography.labelMedium,
                        Palette.muted, TextAlign.Center)
                }
            }
            shown.weeks.forEach { week ->
                Row {
                    week.forEach { date ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (date != null) Day(date, shown.days[date], today, opened == date) { opened = date.takeIf { opened != date } }
                        }
                    }
                }
            }
        }
        opened?.let { date -> shown.days[date]?.let { DayDone(date, it) } }
        Legend()
    }
}

/** "9 classes · 3 on your own · strain or pain on 2 days", or that the month has nothing; until the practice is read,
 *  that it is loading, or a way to try again. */
@Composable
private fun MonthLine(vm: AppViewModel, m: PracticeMonth) {
    val counts = listOf(R.plurals.month_classes to m.classes, R.plurals.month_alone to m.alone, R.plurals.month_strain to m.strainDays)
        .filter { (_, n) -> n > 0 }.map { (words, n) -> pluralStringResource(words, n, n) }
    val text = when {
        !vm.practiceRead -> stringResource(if (mayStillCome(vm)) R.string.loading else R.string.not_loaded)
        else -> counts.joinToString("\u00A0· ").ifEmpty { stringResource(R.string.month_empty) }
    }
    Text(text, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium.copy(lineBreak = LineBreak.Heading), // on two lines, two even ones, no dot first
        color = Palette.muted, textAlign = TextAlign.Center)
    if (!vm.practiceRead && !mayStillCome(vm)) {
        TextButton(onClick = vm::loadPractice, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.try_again)) }
    }
}

/** One day of the grid: its number, over its marks when something was [done], in an outline when it is [today]. A day
 *  with something done can be tapped. It is spoken whole: "Tuesday 8 December. Class. Strain or pain". */
@Composable
private fun Day(date: LocalDate, done: PracticeDay?, today: LocalDate, open: Boolean, tap: () -> Unit) {
    val came = done?.classes.orEmpty().isNotEmpty()
    val alone = done?.alone.orEmpty().isNotEmpty()
    val strain = done?.strain == true
    val spoken = listOfNotNull(
        dateFormat("EEEE d MMMM").format(date), stringResource(R.string.today).takeIf { date == today }, stringResource(R.string.mark_class).takeIf { came },
        stringResource(R.string.mark_alone).takeIf { alone }, stringResource(R.string.mark_strain).takeIf { strain },
    ).joinToString(". ")
    val behind = if (open) Palette.mossLight else Palette.paper
    val size = with(LocalDensity.current) { minOf(15.sp.toDp(), 18.dp).toSp() } // no larger than the class's disc holds
    Box(
        Modifier.widthIn(max = 48.dp).fillMaxWidth().height(48.dp).clip(MaterialTheme.shapes.small).background(behind)
            .then(if (date == today) Modifier.border(1.5.dp, Palette.muted, MaterialTheme.shapes.small) else Modifier)
            .then(if (done != null) Modifier.clickable(role = Role.Button, onClick = tap) else Modifier)
            .semantics(mergeDescendants = true) {
                contentDescription = spoken
                if (open) selected = true
            }
            .drawBehind { marks(came, alone, strain, behind) },
        contentAlignment = Alignment.Center,
    ) {
        Text(dateFormat("d").format(date), Modifier.clearAndSetSemantics { }, maxLines = 1, softWrap = false,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = size, lineHeight = size),
            color = if (came) Color.White else if (date > today) Palette.muted else Palette.ink)
    }
}

/** A day's marks: a filled disc for a class, a ring for practice on one's own, both when both, and a small dot at the
 *  corner for strain or pain, set off by a rim of the colour [behind] it. */
private fun DrawScope.marks(came: Boolean, alone: Boolean, strain: Boolean, behind: Color) {
    val half = minOf(size.width, size.height) / 2
    if (came) drawCircle(Palette.moss, half * 0.66f)
    if (alone) drawCircle(Palette.saffron, half * 0.8f, style = Stroke(2.dp.toPx()))
    if (strain) {
        val corner = center + Offset(half * 0.62f, half * -0.62f)
        drawCircle(behind, half * 0.26f, corner)
        drawCircle(Palette.danger, half * 0.19f, corner)
    }
}

/** What was done on the day opened: each class with its time and its moods, then each practice on one's own with its
 *  time, length and items, each with the items that had strain or pain. */
@Composable
private fun DayDone(date: LocalDate, done: PracticeDay) {
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalDivider(color = Palette.line)
        Text(dateFormat("EEEE d MMMM").format(date), style = MaterialTheme.typography.titleMedium, color = Palette.moss)
        done.classes.forEach {
            ClassMoods(it, timeLabel(it.at))
            Strain(it.strain)
        }
        done.alone.forEach {
            SoloDay(it, dateFormat("h:mm a").format(it.at.atZone(ZoneId.systemDefault())), lines = Int.MAX_VALUE)
            Strain(it.strain)
        }
        HorizontalDivider(color = Palette.line)
    }
}

@Composable
private fun Strain(items: List<String>) {
    if (items.isEmpty()) return
    Text(stringResource(R.string.strain_in, items.joinToString(", ")), style = MaterialTheme.typography.bodyMedium, color = Palette.danger)
}

/** The marks and what each means. */
@Composable
private fun Legend() {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Meaning(R.string.mark_class) { Box(Modifier.size(18.dp).drawBehind { marks(came = true, alone = false, strain = false, Palette.paper) }) }
        Meaning(R.string.mark_alone) { Box(Modifier.size(18.dp).drawBehind { marks(came = false, alone = true, strain = false, Palette.paper) }) }
        Meaning(R.string.mark_strain) { Dot(Palette.danger) }
        Meaning(R.string.today) { Box(Modifier.size(14.dp).border(1.5.dp, Palette.muted, RoundedCornerShape(4.dp))) }
    }
}

@Composable
private fun Meaning(words: Int, mark: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) { mark() }
        Text(stringResource(words), style = MaterialTheme.typography.labelMedium, color = Palette.muted)
    }
}
