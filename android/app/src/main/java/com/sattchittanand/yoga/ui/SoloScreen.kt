package com.sattchittanand.yoga.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.SoloRun
import com.sattchittanand.yoga.practised
import kotlinx.coroutines.delay

/** Choosing what to practise on one's own: poses from the library, each with a tap, in the order tapped; or the last class
 *  or a whole sequence, to start from. [close] when leaving it, or once the practice has started. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SoloChoose(vm: AppViewModel, close: () -> Unit) {
    BackHandler(onBack = close)
    val curricula = vm.curricula ?: return Waiting(vm, vm::refresh)
    var chosen by rememberSaveable { mutableStateOf(listOf<String>()) }
    var from by rememberSaveable { mutableStateOf<String?>(null) } // the sequence repeated, for its doses and cues
    var start by rememberSaveable { mutableStateOf<String?>(null) } // what the list was filled with: a sequence, or the last class
    val last = vm.practice.firstOrNull { it.curriculum != null || it.sequence.isNotEmpty() }
    val fill = { name: String, sequence: String?, items: List<String> ->
        val again = start == name // a second tap empties the list
        start = name.takeUnless { again }
        from = sequence.takeUnless { again }
        chosen = if (again) emptyList() else items.distinct().filter { curricula.library[it]?.hidden != true }
    }
    Column(Modifier.fillMaxSize()) {
        PoseLibrary(curricula.choices, vm.prefs.lang, Modifier.weight(1f), chosen, head = {
            whole { BackHeader(stringResource(R.string.practise_alone), close) }
            whole {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (last != null) {
                        StartChip(stringResource(R.string.last_class), start == LAST) {
                            fill(LAST, last.curriculum, last.sequence.ifEmpty { curricula.find(last.curriculum)?.items?.map { it.item }.orEmpty() })
                        }
                    }
                    curricula.curricula.forEach { c -> StartChip(c.name, start == c.key) { fill(c.key, c.key, c.items.map { it.item }) } }
                }
            }
        }) { item -> chosen = if (item in chosen) chosen - item else chosen + item }
        Button(
            onClick = { vm.solo = SoloRun.start(chosen, from, SystemClock.elapsedRealtime()); close() }, enabled = chosen.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).heightIn(min = 52.dp),
        ) { Text(stringResource(R.string.start_count, chosen.size)) }
    }
}

private const val LAST = "last"

@Composable
private fun StartChip(words: String, on: Boolean, onClick: () -> Unit) = Toggle(words, on, Palette.moss, onClick = onClick)

/** One pose at a time: how it moves, how much and how, the stopwatch, how it went, strain or pain and a note; then the
 *  next, and Finish, which sends it all. The cross asks first: nothing is saved until the practice is finished. */
@Composable
fun SoloPractise(vm: AppViewModel, run: SoloRun) {
    var leaving by remember { mutableStateOf(false) }
    val saved = stringResource(R.string.solo_saved)
    BackHandler { leaving = true }
    if (leaving) Leaving(something = run.entries().isNotEmpty(), finish = { vm.finishSolo(saved) }, leave = { vm.solo = null }) { leaving = false }
    val curricula = vm.curricula ?: return Waiting(vm, vm::refresh)
    val f = run.current
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(run.runningSince) {
        while (run.runningSince != null) {
            now = SystemClock.elapsedRealtime()
            val current = vm.solo
            if (current != null && current.held(now) >= SoloRun.MAX_HOLD_MS) { // the stopwatch stops at 60:00
                vm.solo = current.stopped(now)
                break
            }
            delay(200)
        }
    }
    val lang = vm.prefs.lang
    val about = curricula.library[f.item]
    val name = about?.short(lang) ?: f.item
    val practised = curricula.practised(f.item, run.curriculum, vm.user?.tag)
    val last = run.at == run.said.size - 1
    fun go(to: Int) { vm.solo = run.moved(to, SystemClock.elapsedRealtime()) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start = 8.dp, end = 20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(onClick = { leaving = true }) { Icon(Icons.Filled.Close, stringResource(R.string.leave), tint = Palette.moss) }
            LinearProgressIndicator({ (run.at + 1f) / run.said.size }, Modifier.weight(1f).clearAndSetSemantics { }, color = Palette.moss, trackColor = Palette.line, drawStopIndicator = {})
            Text(stringResource(R.string.item_of, run.at + 1, run.said.size), Modifier.padding(start = 8.dp), style = MaterialTheme.typography.labelLarge, color = Palette.muted)
        }
        key(run.at) { // each pose from its top
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ClipCard(f.item, name, practised.sequence)
                HowToPractise(practised) {
                    Text(name, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    if (lang == "en" && about != null) Text(about.english, style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                }
                Stopwatch((run.held(now) / 1000).toInt(), running = run.runningSince != null) { vm.solo = run.toggled(SystemClock.elapsedRealtime()) }
                Text(stringResource(R.string.how_did_it_go), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                Answers(f.reaction) { vm.solo = run.changed(f.copy(reaction = it)) }
                StrainAndNote(f) { vm.solo = run.changed(it) }
            }
        }
        Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (run.at > 0) {
                OutlinedIconButton(onClick = { go(run.at - 1) }, Modifier.size(52.dp), border = BorderStroke(1.5.dp, Palette.edge)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.pose_before), tint = Palette.moss) }
            }
            Button(onClick = { if (last) vm.finishSolo(saved) else go(run.at + 1) }, Modifier.weight(1f).heightIn(min = 52.dp)) {
                Text(stringResource(if (last) R.string.finish else R.string.next_pose))
                if (!last) {
                    Spacer(Modifier.width(10.dp))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun Stopwatch(seconds: Int, running: Boolean, toggle: () -> Unit) {
    Surface(color = Palette.mossLight, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.padding(start = 20.dp, top = 8.dp, bottom = 8.dp, end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            FitText(stopwatch(seconds), Modifier.weight(1f), TextStyle(fontSize = 42.sp, lineHeight = 50.sp, fontFeatureSettings = "tnum"), Palette.ink)
            FilledIconButton(onClick = toggle, Modifier.size(60.dp)) {
                Icon(if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow, stringResource(if (running) R.string.watch_stop else R.string.watch_start), Modifier.size(32.dp))
            }
        }
    }
}

/** Leaving a practice under way: to keep what was done so far ([something]), to let it go, or to go on. */
@Composable
private fun Leaving(something: Boolean, finish: () -> Unit, leave: () -> Unit, stay: () -> Unit) {
    AlertDialog(
        onDismissRequest = stay,
        title = { Text(stringResource(R.string.leave_title)) },
        text = { Text(stringResource(R.string.leave_body)) },
        confirmButton = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
                if (something) Button(onClick = { stay(); finish() }) { Text(stringResource(R.string.finish_here)) }
                TextButton(onClick = stay) { Text(stringResource(R.string.keep_going)) }
                TextButton(onClick = { stay(); leave() }) { Text(stringResource(R.string.leave), color = Palette.danger) }
            }
        },
    )
}
