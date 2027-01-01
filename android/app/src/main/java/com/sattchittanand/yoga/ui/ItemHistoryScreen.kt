package com.sattchittanand.yoga.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.ItemSummary
import com.sattchittanand.yoga.Limits
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.Student
import com.sattchittanand.yoga.Trend
import kotlin.math.roundToInt

/** The reaction word nearest an average on the 1 to 4 scale. */
@Composable
private fun reactionWord(average: Double) = stringResource(REACTIONS[(average.roundToInt() - 1).coerceIn(0, 3)])

/** Who wrote the feedback, as the viewer reads it: the teacher's name for a student, "You" for the teacher. */
@Composable
private fun wroteLabel(teacherViewing: Boolean) =
    if (teacherViewing) stringResource(R.string.you_wrote) else stringResource(R.string.teacher_wrote, LocalTeacher.current)

/** How often, in class and solo: "9 times in class · 5 solo". */
@Composable
private fun timesLine(inClass: Int, solo: Int) = listOfNotNull(
    pluralStringResource(R.plurals.times_in_class, inClass, inClass).takeIf { inClass > 0 },
    pluralStringResource(R.plurals.times_solo, solo, solo).takeIf { solo > 0 },
).joinToString(" · ")

/** The answers a pose has had lately, as a plant and its word; nothing for one answered less than twice. */
@Composable
private fun Lately(trend: Trend?) {
    if (trend == null) return
    Plant(trend.recent.roundToInt())
    Text(reactionWord(trend.recent), style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), color = Palette.muted, textAlign = TextAlign.Center)
}

/** The first few of the poses a student has practised, those that need a look first: each its picture, its name and how it
 *  has gone lately, with strain or pain in red. */
@Composable
fun ItemTiles(vm: AppViewModel, items: List<ItemSummary>, reload: () -> Unit, open: (String) -> Unit) {
    val curricula = vm.curricula
    if (curricula == null || items.isEmpty()) return ItemList(vm, items, teacherViewing = false, reload = reload, open = open)
    val shown = items.take(tilesInARow())
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        shown.forEach { s ->
            Surface({ open(s.item) }, Modifier.weight(1f).fillMaxHeight(), color = Palette.paper, shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, Palette.line)) {
                Column(Modifier.padding(horizontal = 4.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PosePicture(s.item, Modifier.size(64.dp))
                    WholeWords(curricula.library[s.item]?.short(vm.prefs.lang) ?: s.item, Modifier.fillMaxWidth(),
                        MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), textAlign = TextAlign.Center)
                    if (s.trend != null) Lately(s.trend)
                    else WholeWords(timesLine(s.inClass, s.solo), Modifier.fillMaxWidth(), MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), Palette.muted, TextAlign.Center)
                    if (s.painTimes > 0) {
                        WholeWords(pluralStringResource(R.plurals.pain_short, s.painTimes, s.painTimes), Modifier.fillMaxWidth(),
                            MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), Palette.danger, TextAlign.Center)
                    }
                }
            }
        }
        repeat(tilesInARow() - shown.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** Each item a student has practised: its picture, how often, how it has gone lately, strain or pain, and whether the
 *  teacher wrote. [teacherViewing] when the teacher reads it; [reload] to try loading it again. */
@Composable
fun ItemList(vm: AppViewModel, items: List<ItemSummary>, teacherViewing: Boolean, reload: () -> Unit, open: (String) -> Unit) {
    val curricula = vm.curricula
    if (curricula == null || (items.isEmpty() && (vm.busy || vm.error != null))) return Waiting(vm, reload, Modifier.fillMaxWidth())
    if (items.isEmpty()) {
        Text(stringResource(if (teacherViewing) R.string.no_items_teacher else R.string.no_items), style = MaterialTheme.typography.bodyMedium,
            color = Palette.muted)
        return
    }
    ListCard(*items.map<ItemSummary, @Composable () -> Unit> { s ->
        {
            Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { open(s.item) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PosePicture(s.item, Modifier.size(52.dp))
                Column(Modifier.weight(1f)) {
                    Text(curricula.library[s.item]?.short(vm.prefs.lang) ?: s.item, style = MaterialTheme.typography.titleMedium)
                    timesLine(s.inClass, s.solo).takeIf { it.isNotEmpty() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.muted) }
                    if (s.painTimes > 0) Text(pluralStringResource(R.plurals.pain_times, s.painTimes, s.painTimes), style = MaterialTheme.typography.bodyMedium, color = Palette.danger)
                    if (s.teacherSaid != null) Text(wroteLabel(teacherViewing), style = MaterialTheme.typography.labelMedium, color = Palette.moss)
                }
                Column(Modifier.width(72.dp), horizontalAlignment = Alignment.CenterHorizontally) { Lately(s.trend) }
            }
        }
    }.toTypedArray())
}

/** The first answers against the latest, as the plant grew. */
@Composable
private fun FromTo(trend: Trend) {
    val spoken = stringResource(R.string.trend_line, reactionWord(trend.early), reactionWord(trend.recent))
    Row(Modifier.clearAndSetSemantics { contentDescription = spoken }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) { Lately(trend.copy(recent = trend.early)) }
        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = Palette.muted)
        Column(horizontalAlignment = Alignment.CenterHorizontally) { Lately(trend) }
    }
}

/** One item's history for one student: the summary, the teacher's feedback, and each time, newest first. For the
 *  teacher ([student] given), a box to write feedback on it. */
@Composable
fun ItemHistoryScreen(vm: AppViewModel, item: String, student: Student?, back: () -> Unit) {
    LaunchedEffect(item, student) { vm.loadItem(item, student?.user?.id) }
    val h = vm.itemHistory?.takeIf { it.item == item }
    val title = vm.curricula?.library?.get(item)?.short(vm.prefs.lang) ?: item
    var draft by rememberSaveable(item) { mutableStateOf("") }
    val sent = stringResource(R.string.feedback_sent)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BackHeader(title, back)
        student?.let { Text(it.user.name, style = MaterialTheme.typography.bodyMedium, color = Palette.muted) }
        if (h == null) {
            Waiting(vm, { vm.loadItem(item, student?.user?.id) }, Modifier.fillMaxWidth())
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            PosePicture(item, Modifier.size(96.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(listOfNotNull(timesLine(h.inClass, h.solo).ifEmpty { null }, h.entries.lastOrNull()?.at?.let { stringResource(R.string.since, dayLabel(it)) })
                    .joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
                h.holds?.let { Text(stringResource(R.string.holds_line, stopwatch(it.longest), stopwatch(it.recent)), style = MaterialTheme.typography.bodyMedium) }
                if (h.painTimes > 0) Text(pluralStringResource(R.plurals.pain_times, h.painTimes, h.painTimes), style = MaterialTheme.typography.bodyMedium, color = Palette.danger)
            }
        }
        h.trend?.let { FromTo(it) }
        if (h.feedback.isNotEmpty()) {
            Text(wroteLabel(student != null), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            h.feedback.forEach { (at, text) ->
                SectionCard(tint = Palette.mossLight) {
                    Text("“$text”", style = MaterialTheme.typography.bodyLarge)
                    Text(dayLabel(at), style = MaterialTheme.typography.labelMedium, color = Palette.muted)
                }
            }
        }
        if (student != null) {
            val about = vm.curricula?.library?.get(item)?.short(vm.prefs.lang) ?: item
            LimitedField(draft, { draft = it }, Limits.ITEM_FEEDBACK,
                placeholder = { Text(stringResource(R.string.feedback_for, student.user.name.substringBefore(' '), about)) }, minLines = 2)
            val sending = vm.saving("item-feedback")
            Button(onClick = { if (!sending) vm.sendItemFeedback(student.user.id, item, draft, sent) { draft = "" } }, enabled = draft.isNotBlank()) {
                SavingLabel(stringResource(R.string.send), sending)
            }
        }
        if (h.entries.isNotEmpty()) {
            Text(stringResource(R.string.each_time), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            SectionCard {
                h.entries.forEachIndexed { i, e ->
                    if (i > 0) HorizontalDivider(color = Palette.line)
                    Row(verticalAlignment = Alignment.Top) {
                        Text(dayLabel(e.at), Modifier.weight(0.4f), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                        Column(Modifier.weight(0.6f)) {
                            if (e.solo) {
                                Text(e.heldSeconds?.let { stringResource(R.string.solo_held, stopwatch(it)) } ?: stringResource(R.string.solo),
                                    style = MaterialTheme.typography.labelMedium, color = Palette.moss)
                            }
                            e.reaction?.let {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Plant(it, size = 24.dp)
                                    Text(stringResource(REACTIONS[it - 1]), style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                            if (e.pain) Text(stringResource(R.string.pain_flag), style = MaterialTheme.typography.bodyMedium, color = Palette.danger)
                            e.note?.let { Text("“$it”", style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            }
        }
    }
}
