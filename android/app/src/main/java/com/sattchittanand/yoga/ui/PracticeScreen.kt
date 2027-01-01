package com.sattchittanand.yoga.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.JoinedClass
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.RefusedPractice
import com.sattchittanand.yoga.SoloSession

/** The student's practice: practice on one's own, the totals, the month ([MonthCard]), and how each pose has gone, the
 *  first few here and all of them on a page of their own; each opens its history. */
@Composable
fun PracticeScreen(vm: AppViewModel) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var all by rememberSaveable { mutableStateOf(false) }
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
    if (all) {
        BackHandler { all = false }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BackHeader(stringResource(R.string.each_item), { all = false })
            ItemList(vm, vm.items, teacherViewing = false, reload = { vm.loadItems() }) { open = it }
        }
        return
    }
    LaunchedEffect(Unit) {
        vm.loadPractice()
        vm.loadItems()
    }
    val stats = vm.stats ?: return Waiting(vm, vm::refresh)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.tab_practice), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
        SendError(vm)
        vm.refusedPractice.forEach { Refused(vm, it) }
        PractiseCard { choosing = true }
        if (vm.soloSessions.any { it.notSent }) {
            Text(stringResource(R.string.solo_not_sent), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        }
        StatTiles(
            Stat("%d".format(locale(), stats.classesJoined), stringResource(R.string.classes_joined), Icons.Filled.Videocam),
            Stat("%d".format(locale(), stats.streakDays), stringResource(R.string.streak), Icons.Filled.Repeat, spoken = stringResource(R.string.streak_spoken)),
            Stat(stats.moodChange?.let { "%+.1f".format(locale(), it) } ?: "–", stringResource(R.string.mood_lift), faces = "😐 → 🙂",
                spoken = stringResource(R.string.mood_lift_spoken)),
        )
        MonthCard(vm)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.each_item), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            if (vm.items.isNotEmpty()) TextButton(onClick = { all = true }) { Text(stringResource(R.string.all)); Chevron() }
        }
        ItemTiles(vm, vm.items, reload = { vm.loadItems() }) { open = it }
    }
}

/** The way to practice on one's own. */
@Composable
private fun PractiseCard(onClick: () -> Unit) {
    Surface(onClick, color = Palette.moss, contentColor = Color.White, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PosePicture("virabhadrasana", Modifier.size(72.dp), background = Palette.cream)
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.practise_alone), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.practise_alone_help), style = MaterialTheme.typography.bodyMedium, color = Palette.mossLight)
            }
            Icon(Icons.Filled.PlayCircle, null, Modifier.size(36.dp))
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
