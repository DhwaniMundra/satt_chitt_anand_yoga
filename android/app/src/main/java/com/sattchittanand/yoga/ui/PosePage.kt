package com.sattchittanand.yoga.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.ClassSession
import com.sattchittanand.yoga.Practised
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.planOf
import com.sattchittanand.yoga.practised

/** The sequence of the next class, opened from the Today tab: a tile for each step, each opening its page. Refresh brings a
 *  change the teacher has just made. */
@Composable
fun SequencePage(vm: AppViewModel, session: ClassSession, title: String, back: () -> Unit) {
    val curricula = vm.curricula ?: return Waiting(vm, vm::refresh)
    val plan = curricula.planOf(session) ?: return Waiting(vm, vm::refresh)
    var open by rememberSaveable { mutableStateOf<Int?>(null) }
    val grid = rememberSaveableStateHolder() // still where it was on coming back from a pose
    BackHandler(onBack = back)
    plan.items.getOrNull(open ?: -1)?.let { step ->
        val practised = Practised(curricula.practised(step.item, session.curriculum, vm.user?.tag).sequence, step)
        return PosePage(vm, step.item, practised) { open = null }
    }
    grid.SaveableStateProvider("grid") {
        LazyVerticalGrid(GridCells.Fixed(tilesInARow()), Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            whole {
                BackHeader(title, back) {
                    IconButton(onClick = vm::refresh) { Icon(Icons.Filled.Refresh, stringResource(R.string.refresh), tint = Palette.moss) }
                }
            }
            whole {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (session.sequence == null && plan.name.isNotEmpty()) Pill(plan.name, Palette.saffronLight, Palette.ink)
                        Text(pluralStringResource(R.plurals.steps_to_open, plan.items.size, plan.items.size), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                    }
                    if (session.sequence != null) SequenceChanged()
                }
            }
            itemsIndexed(plan.items) { i, step ->
                PoseTile(step.item, curricula.library[step.item]?.short(vm.prefs.lang) ?: step.item, line = doseLabel(step), sequence = session.curriculum) { open = i }
            }
        }
    }
}

/** That the teacher has given this class a list of its own. */
@Composable
fun SequenceChanged() {
    Text(stringResource(R.string.sequence_changed, LocalTeacher.current), style = MaterialTheme.typography.bodyMedium, color = Palette.moss)
}

/** One pose: how it moves, how much and how, and, once the teacher has confirmed them, what it does and when to take care. */
@Composable
fun PosePage(vm: AppViewModel, item: String, practised: Practised, back: () -> Unit) {
    BackHandler(onBack = back)
    val lang = vm.prefs.lang
    val about = vm.curricula?.library?.get(item)
    val name = about?.short(lang) ?: item
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BackHeader(name, back)
        ClipCard(item, name, practised.sequence)
        val english = about?.english?.takeIf { lang == "en" && it.isNotEmpty() }
        HowToPractise(practised, english?.let { { Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.muted) } })
        Points(stringResource(R.string.benefits), about?.benefits.orEmpty(), Icons.Filled.CheckCircle, Palette.moss)
        Points(stringResource(R.string.cautions), about?.cautions.orEmpty(), Icons.Filled.Warning, Palette.danger)
    }
}

/** How much of a pose, beside its [name] if it is given, and how to do it. */
@Composable
fun HowToPractise(practised: Practised, name: (@Composable () -> Unit)?) {
    val plan = practised.plan
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (name != null) Column(Modifier.weight(1f)) { name() }
            plan?.let { doseLabel(it) }?.takeIf { it.isNotEmpty() }?.let { Pill(it) }
        }
        plan?.cue?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
    }
}

@Composable
private fun Points(title: String, lines: List<String>, icon: ImageVector, color: Color) {
    if (lines.isEmpty()) return
    SectionCard {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Lines(lines, icon, color)
    }
}

/** Lines of text, each after its icon. */
@Composable
fun Lines(lines: List<String>, icon: ImageVector, color: Color) {
    lines.forEach {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, Modifier.padding(top = 2.dp).size(20.dp), tint = color)
            Text(it, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
