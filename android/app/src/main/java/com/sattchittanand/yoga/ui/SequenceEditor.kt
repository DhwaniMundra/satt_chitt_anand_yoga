package com.sattchittanand.yoga.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.ClassSession
import com.sattchittanand.yoga.Curricula
import com.sattchittanand.yoga.PlanItem
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.moved
import com.sattchittanand.yoga.planOf
import com.sattchittanand.yoga.restoredList
import com.sattchittanand.yoga.saved
import com.sattchittanand.yoga.stepped
import com.sattchittanand.yoga.usual
import com.sattchittanand.yoga.with

private val ListSaver = Saver<List<PlanItem>, String>(save = { it.saved() }, restore = { restoredList(it) })

/** One class's own list, for the teacher to change, also while the class runs: a tap on a pose opens what can be done
 *  with it (how much, up, down, out, and another pose after it), so the rest of the list stays short and the buttons
 *  large. It starts from the class's list as it is, or from [format], the set format chosen; saved, it is everyone's in
 *  this class alone. Until then nothing changes for anyone, and leaving asks first. */
@Composable
fun SequenceEditor(vm: AppViewModel, session: ClassSession, format: String, close: () -> Unit) {
    val curricula = vm.curricula ?: return Waiting(vm, vm::refresh)
    val before = session.sequence ?: curricula.find(format)?.items.orEmpty()
    var list by rememberSaveable(session.id, stateSaver = ListSaver) { mutableStateOf(before) }
    var open by rememberSaveable(session.id) { mutableStateOf<Int?>(null) }
    var addAt by rememberSaveable(session.id) { mutableStateOf<Int?>(null) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    val changed = list != before
    val leave = { if (changed) leaving = true else close() }
    addAt?.let { at ->
        BackHandler { addAt = null }
        return AddPose(curricula, vm.prefs.lang, list.map { it.item }, { addAt = null }) { pose ->
            list = list.with(curricula.usual(pose, format), at)
            open = at
            addAt = null
        }
    }
    BackHandler(onBack = leave)
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BackHeader(stringResource(R.string.class_sequence), leave)
            Text("${session.batch.name} · ${dayLabel(session.startsAt)} · ${timeLabel(session.startsAt)}", color = Palette.muted)
            Text(stringResource(R.string.sequence_help), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
            list.forEachIndexed { i, pose ->
                PoseRow(i + 1, curricula.library[pose.item]?.title(vm.prefs.lang) ?: pose.item, pose, open == i, { open = if (open == i) null else i }) {
                    PoseControls(
                        pose, first = i == 0, last = i == list.lastIndex,
                        amount = { more -> list = list.toMutableList().also { it[i] = pose.stepped(more) } },
                        move = { to -> list = list.moved(i, i + to); open = i + to },
                        remove = { list = list.filterIndexed { at, _ -> at != i }; open = null },
                        addAfter = { addAt = i + 1 },
                    )
                }
            }
            if (open == null) {
                OutlinedButton(onClick = { addAt = list.size }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.add_pose)) }
            }
        }
        val saving = vm.saving("sequence:${session.id}")
        val saved = stringResource(R.string.saved)
        Button(onClick = { if (!saving) vm.saveSequence(session.id, format, list, saved, close) }, enabled = changed && list.isNotEmpty(),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).height(56.dp)) {
            SavingLabel(stringResource(R.string.save), saving)
        }
    }
    if (leaving) {
        AlertDialog(
            onDismissRequest = { leaving = false },
            title = { Text(stringResource(R.string.leave_unsaved)) },
            confirmButton = { TextButton(onClick = { leaving = false; close() }) { Text(stringResource(R.string.leave)) } },
            dismissButton = { TextButton(onClick = { leaving = false }) { Text(stringResource(R.string.keep_changing)) } },
        )
    }
}

/** A pose of the list: its number, its name and how much, and once tapped, [controls]. */
@Composable
private fun PoseRow(number: Int, title: String, pose: PlanItem, open: Boolean, tap: () -> Unit, controls: @Composable () -> Unit) {
    Surface(
        onClick = tap, shape = MaterialTheme.shapes.small, color = if (open) Palette.mossLight else Palette.paper,
        border = BorderStroke(1.dp, if (open) Palette.moss else Palette.line), modifier = Modifier.fillMaxWidth().semantics { if (open) selected = true },
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("%d".format(locale(), number), style = MaterialTheme.typography.labelLarge, color = Palette.muted)
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                if (!open) Text(doseLabel(pose), style = MaterialTheme.typography.labelLarge, color = Palette.moss)
            }
            if (open) controls()
        }
    }
}

@Composable
private fun PoseControls(pose: PlanItem, first: Boolean, last: Boolean, amount: (Boolean) -> Unit, move: (Int) -> Unit, remove: () -> Unit, addAfter: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Step(Icons.Filled.Remove, R.string.less) { amount(false) }
        Text(doseLabel(pose), Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = Palette.moss, textAlign = TextAlign.Center)
        Step(Icons.Filled.Add, R.string.more) { amount(true) }
        Spacer(Modifier.padding(horizontal = 4.dp))
        Step(Icons.Filled.ArrowUpward, R.string.move_up, enabled = !first) { move(-1) }
        Step(Icons.Filled.ArrowDownward, R.string.move_down, enabled = !last) { move(1) }
    }
    Wide(R.string.add_pose_after, Palette.moss, addAfter)
    Wide(R.string.remove_pose, Palette.danger, remove)
}

@Composable
private fun Wide(words: Int, color: Color, tap: () -> Unit) {
    OutlinedButton(onClick = tap, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), border = BorderStroke(1.dp, color),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color)) { Text(stringResource(words)) }
}

@Composable
private fun Step(icon: ImageVector, words: Int, enabled: Boolean = true, tap: () -> Unit) {
    FilledTonalIconButton(onClick = tap, enabled = enabled) { Icon(icon, stringResource(words)) }
}

/** A pose from the studio's library, to add to the class; one that is in it already is not offered. */
@Composable
private fun AddPose(curricula: Curricula, lang: String, without: List<String>, back: () -> Unit, add: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BackHeader(stringResource(R.string.add_pose), back)
        LibrarySearch(curricula, lang, without, add)
    }
}

/** On a class's card: its own list, once it has one, with the ways to change it and to go back to what the class
 *  followed before, a set format or each student's tag; or, under those to choose from, the way to change the one
 *  chosen. */
@Composable
fun OwnSequence(vm: AppViewModel, session: ClassSession, change: () -> Unit) {
    val curricula = vm.curricula ?: return
    if (session.sequence == null) {
        OutlinedButton(onClick = change, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.change_sequence)) }
        return
    }
    val back = curricula.find(session.ownCurriculum)?.name ?: stringResource(R.string.each_students_tag)
    var goingBack by rememberSaveable(session.id) { mutableStateOf(false) }
    curricula.find(session.curriculum)?.let {
        Text(stringResource(R.string.sequence_from, it.name), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
    }
    curricula.planOf(session)?.let { Sequence(it, curricula, vm.prefs.lang, collapsed = 3) }
    Button(onClick = change, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.change_sequence)) }
    val saving = vm.saving("curriculum:${session.id}:${session.ownCurriculum.orEmpty()}")
    TextButton(onClick = { if (!saving) goingBack = true }) { SavingLabel(stringResource(R.string.back_to_format), saving) }
    if (goingBack) {
        AlertDialog(
            onDismissRequest = { goingBack = false },
            title = { Text(stringResource(R.string.back_to_format_ask, back)) },
            text = { Text(stringResource(R.string.back_to_format_why)) },
            confirmButton = { TextButton(onClick = { goingBack = false; vm.setCurriculum(session.id, session.ownCurriculum) }) { Text(stringResource(R.string.back_to_format)) } },
            dismissButton = { TextButton(onClick = { goingBack = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Which set format a class's own list starts from, for a class in which each student follows their own tag. */
@Composable
fun StartFrom(curricula: Curricula, choose: (String) -> Unit, close: () -> Unit) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.start_from)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                curricula.curricula.forEach { c ->
                    OutlinedButton(onClick = { choose(c.key) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(c.name) }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.cancel)) } },
    )
}
