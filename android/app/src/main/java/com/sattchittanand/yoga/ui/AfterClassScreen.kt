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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.ClassAnswers
import com.sattchittanand.yoga.ItemFeedback
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.RecentClass
import com.sattchittanand.yoga.planOf

private val AnswersSaver = Saver<ClassAnswers, String>(save = { it.saved() }, restore = { ClassAnswers.restore(it) })

/** After a class: the mood now, while that is asked ([RecentClass.asksFaces]), then how each item of the class's sequence
 *  went. Every part can be skipped. What was said already is there to change.
 *
 *  The teacher may change the class meanwhile. The day is read again as this opens, and with Refresh; a change then
 *  follows at once while nothing has been said, or when asked for, and otherwise waits at the foot of the screen, so
 *  nothing moves under a finger. What was said stays with its item ([ClassAnswers]). When the day brings an answer the
 *  form was not filled with (from the student's other phone, say), the form takes it in, under what was said here. */
@Composable
fun AfterClassScreen(vm: AppViewModel, recent: RecentClass, close: () -> Unit) {
    val (session, before) = recent
    val curricula = vm.curricula
    val now = curricula?.planOf(session)?.items?.map { it.item }?.distinct()
    var mood by rememberSaveable(session.id) { mutableStateOf(before?.mood) }
    var answers by rememberSaveable(session.id, stateSaver = AnswersSaver) { mutableStateOf(ClassAnswers.open(now.orEmpty(), before)) }
    var asked by rememberSaveable { mutableStateOf(false) } // Refresh was tapped, and the day is being read
    val changed = now != null && answers.differsFrom(now)
    val clock = rememberNow()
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
                    BackHeader(stringResource(R.string.how_did_it_go), close) {
                        IconButton(onClick = { asked = true; vm.refresh() }) { Icon(Icons.Filled.Refresh, stringResource(R.string.refresh), tint = Palette.moss) }
                    }
                    Text("${session.batch.name} · ${momentLabel(session.startsAt)}", style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                }
            }
            if (recent.asksFaces(clock)) item {
                SectionCard(tint = Palette.saffronLight) {
                    Text(stringResource(R.string.how_feel_after), style = MaterialTheme.typography.titleMedium)
                    MoodPicker(mood) { mood = it }
                }
            }
            if (curricula != null) {
                fun title(item: String) = curricula.library[item]?.short(vm.prefs.lang) ?: item
                if (answers.poses.isNotEmpty()) {
                    item { Text(stringResource(R.string.after_class_help), style = MaterialTheme.typography.bodyMedium, color = Palette.muted) }
                }
                items(answers.poses, key = { it }) { item -> ItemCard(title(item), answers.of(item)) { answers = answers.changed(it) } }
                if (answers.gone.isNotEmpty()) item { Label(stringResource(R.string.no_longer_in_class)) }
                items(answers.gone, key = { it }) { item -> ItemCard(title(item), answers.of(item)) { answers = answers.changed(it) } }
            }
            item {
                Spacer(Modifier.height(4.dp))
                Button(onClick = { vm.sendAfterClass(recent, mood, answers, close) },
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

/** One pose: its picture, the four answers, strain or pain, and a note. */
@Composable
private fun ItemCard(title: String, f: ItemFeedback, change: (ItemFeedback) -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PosePicture(f.item, Modifier.size(48.dp))
            Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        }
        Answers(f.reaction) { change(f.copy(reaction = it)) }
        StrainAndNote(f, change)
    }
}
