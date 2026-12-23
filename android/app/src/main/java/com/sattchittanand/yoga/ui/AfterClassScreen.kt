package com.sattchittanand.yoga.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.ClassAnswers
import com.sattchittanand.yoga.ClassSession
import com.sattchittanand.yoga.ItemFeedback
import com.sattchittanand.yoga.Limits
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.Said
import com.sattchittanand.yoga.planOf

private val AnswersSaver = Saver<ClassAnswers, String>(save = { it.saved() }, restore = { ClassAnswers.restore(it) })

/** After class: the mood now, then how each item of the class's sequence went. Every part can be skipped. With
 *  [before], what was said already, to change.
 *
 *  The teacher may change the class meanwhile. The day is read again as this opens, and with Refresh; a change then
 *  follows at once while nothing has been said, or when asked for, and otherwise waits at the foot of the screen, so
 *  nothing moves under a finger. What was said stays with its item ([ClassAnswers]). When the day brings an answer the
 *  form was not filled with (from the student's other phone, say), the form takes it in, under what was said here. */
@Composable
fun AfterClassScreen(vm: AppViewModel, session: ClassSession, before: Said?, close: () -> Unit) {
    val curricula = vm.curricula
    val now = curricula?.planOf(session)?.items?.map { it.item }?.distinct()
    var mood by rememberSaveable(session.id) { mutableStateOf(before?.mood) }
    var answers by rememberSaveable(session.id, stateSaver = AnswersSaver) { mutableStateOf(ClassAnswers.open(now.orEmpty(), before)) }
    var asked by rememberSaveable { mutableStateOf(false) } // Refresh was tapped, and the day is being read
    val changed = now != null && answers.differsFrom(now)
    LaunchedEffect(session.id) { vm.refreshHome() }
    LaunchedEffect(before) {
        if (before != null && before != answers.before) {
            if (mood == answers.before?.mood) mood = before.mood
            answers = answers.over(before)
        }
    }
    LaunchedEffect(now, vm.refreshing) {
        if (now != null && answers.differsFrom(now) && (asked || answers.poses.isEmpty() || answers.toSend.isEmpty())) answers = answers.following(now)
        if (!vm.refreshing) asked = false
    }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column {
                    BackHeader(stringResource(R.string.how_did_it_go), close)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(session.batch.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = Palette.muted)
                        TextButton(onClick = { asked = true; vm.refresh() }) { Text(stringResource(R.string.refresh)) }
                    }
                }
            }
            item {
                SectionCard(tint = Palette.saffronLight) {
                    Text(stringResource(R.string.how_feel_after), style = MaterialTheme.typography.titleMedium)
                    MoodPicker(mood) { mood = it }
                }
            }
            if (curricula != null) {
                fun title(item: String) = curricula.library[item]?.title(vm.prefs.lang) ?: item
                if (answers.poses.isNotEmpty()) {
                    item { Text(stringResource(R.string.after_class_help), style = MaterialTheme.typography.bodyMedium, color = Palette.muted) }
                }
                items(answers.poses, key = { it }) { item -> ItemCard(title(item), answers.of(item)) { answers = answers.changed(it) } }
                if (answers.gone.isNotEmpty()) item { Label(stringResource(R.string.no_longer_in_class)) }
                items(answers.gone, key = { it }) { item -> ItemCard(title(item), answers.of(item)) { answers = answers.changed(it) } }
            }
            item {
                Spacer(Modifier.height(4.dp))
                Button(onClick = { vm.sendAfterClass(session.id, mood, answers, close) },
                    modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.done)) }
            }
        }
        if (changed) {
            Row(Modifier.fillMaxWidth().background(Palette.saffronLight).padding(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.sequence_changed, LocalTeacher.current), Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium)
                Button(onClick = { now?.let { answers = answers.following(it) } }) { Text(stringResource(R.string.refresh)) }
            }
        }
    }
}

/** One item: its four reactions in a row (tap again to clear), strain or pain, and a note. */
@Composable
private fun ItemCard(title: String, f: ItemFeedback, change: (ItemFeedback) -> Unit) {
    var noting by rememberSaveable(f.item) { mutableStateOf(f.note.isNotEmpty()) } // open when changing a note said before
    LaunchedEffect(f.note.isNotEmpty()) { if (f.note.isNotEmpty()) noting = true } // and when one comes with the day
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            if (!noting) TextButton(onClick = { noting = true }) { Text(stringResource(R.string.add_note)) }
        }
        Choices(REACTIONS.map { stringResource(it) }, f.reaction?.minus(1)) { i ->
            change(f.copy(reaction = if (f.reaction == i + 1) null else i + 1))
        }
        FilterChip(
            selected = f.pain, onClick = { change(f.copy(pain = !f.pain)) }, label = { Text(stringResource(R.string.pain_flag)) },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Palette.danger, selectedLabelColor = Color.White),
        )
        if (noting) LimitedField(f.note, { change(f.copy(note = it)) }, Limits.NOTE, minLines = 2)
    }
}
