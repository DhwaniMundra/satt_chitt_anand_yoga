package com.sattchittanand.yoga.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.JoinedClass
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.RefusedPractice
import com.sattchittanand.yoga.SoloSession
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The student's practice: practice on one's own, the totals, the month ([MonthCard]), how each item has gone (each
 *  opens its history), then the last two weeks: each class with the mood before and after, and each session on one's
 *  own. */
@Composable
fun PracticeScreen(vm: AppViewModel) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }
    var aboutMe by rememberSaveable { mutableStateOf(false) }
    if (aboutMe) return IntakeScreen(vm) { aboutMe = false }
    if (vm.user?.isApproved != true) { // a new student: nothing to show, nor to send, until the teacher places them
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) { WaitingCard(vm) { aboutMe = true } }
        return
    }
    vm.solo?.let {
        SoloPractise(vm, it)
        return
    }
    if (choosing) {
        SoloChoose(vm) { choosing = false }
        return
    }
    open?.let { item ->
        BackHandler { open = null }
        ItemHistoryScreen(vm, item, null) { open = null }
        return
    }
    LaunchedEffect(Unit) {
        vm.loadPractice()
        vm.loadItems()
    }
    val stats = vm.stats ?: return Waiting(vm, vm::refresh)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(R.string.my_practice), style = MaterialTheme.typography.headlineSmall)
        SendError(vm)
        vm.refusedPractice.forEach { Refused(vm, it) }
        Button(onClick = { choosing = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.practise_alone)) }
        StatTiles(
            Stat(stats.classesJoined.toString(), stringResource(R.string.classes_joined), Icons.Filled.Videocam),
            Stat(stats.streakDays.toString(), stringResource(R.string.streak), Icons.Filled.Repeat),
            Stat(stats.moodChange?.let { String.format(Locale.US, "%+.1f", it) } ?: "–", stringResource(R.string.mood_lift), faces = "😐 → 🙂"),
        )
        Text(stringResource(R.string.mood_lift_help), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        Label(stringResource(R.string.my_month))
        MonthCard(vm)
        Label(stringResource(R.string.each_item))
        ItemList(vm, vm.items, teacherViewing = false, reload = { vm.loadItems() }, collapsed = 6) { open = it }
        val twoWeeksAgo = Instant.now().minus(14, ChronoUnit.DAYS)
        val history = (vm.practice.map { it.at to it } + vm.soloSessions.map { it.at to it }).filter { it.first >= twoWeeksAgo }
            .sortedByDescending { it.first }
        if (history.isNotEmpty()) {
            Label(stringResource(R.string.last_two_weeks))
            SectionCard {
                history.forEachIndexed { i, (_, entry) ->
                    if (i > 0) HorizontalDivider(color = Palette.line)
                    if (entry is SoloSession) SoloDay(entry, dayLabel(entry.at)) else ClassMoods(entry as JoinedClass, dayLabel(entry.at))
                }
            }
        }
    }
}

/** A practice on one's own: its length, [moment] (its day, or its time of day) and its items, cut to [lines]. */
@Composable
fun SoloDay(s: SoloSession, moment: String, lines: Int = 2) {
    Column {
        Text(stringResource(R.string.solo_row, stringResource(R.string.minutes, s.minutes)), style = MaterialTheme.typography.bodyLarge)
        Text(moment + " · " + s.items.joinToString(", "), style = MaterialTheme.typography.bodyMedium, color = Palette.muted,
            maxLines = lines, overflow = TextOverflow.Ellipsis)
        if (s.notSent) NotSent()
    }
}

/** A practice on one's own the server refused: why, and to open it again, to change and send, or let it go. */
@Composable
private fun Refused(vm: AppViewModel, r: RefusedPractice) {
    SectionCard(tint = Palette.saffronLight) {
        Text(stringResource(R.string.solo_refused, momentLabel(r.at, midSentence = true), stringResource(R.string.minutes, r.minutes)),
            style = MaterialTheme.typography.titleSmall)
        Text(errorText(r.reason), style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val finishFirst = stringResource(R.string.finish_first)
            // Given up on, it goes again as it was; refused, it opens to change.
            Button(onClick = { vm.openRefused(r, finishFirst) }) {
                Text(stringResource(if (r.reason == "gave_up") R.string.send_again else R.string.open_again))
            }
            TextButton(onClick = { vm.letGo(r) }) { Text(stringResource(R.string.let_go)) }
        }
    }
}

/** A class the student came to: its name, [moment] (its day, or its time of day) and the moods before and after. */
@Composable
fun ClassMoods(c: JoinedClass, moment: String) {
    val words = listOf(R.string.mood_1, R.string.mood_2, R.string.mood_3, R.string.mood_4, R.string.mood_5).map { stringResource(it) }
    // A mood may be missing: none after, if not given; none before, for a class said after without checking in first.
    fun word(mood: Int?) = mood?.takeIf { it in 1..5 }?.let { words[it - 1] } ?: "–"
    fun face(mood: Int?) = mood?.takeIf { it in 1..5 }?.let { MOODS[it - 1] } ?: "–"
    val spoken = "${stringResource(R.string.before)}: ${word(c.moodBefore)}. ${stringResource(R.string.after)}: ${word(c.moodAfter)}."
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(c.name, style = MaterialTheme.typography.bodyLarge)
            Text(moment, style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        }
        Text("${face(c.moodBefore)} → ${face(c.moodAfter)}", fontSize = 22.sp, modifier = Modifier.semantics { contentDescription = spoken })
    }
}
