package com.sattchittanand.yoga.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.RecentClass

/** On the Today tab, the way to the classes of the last seven days, with how many of them the student could still tell about
 *  ([toTell]). */
@Composable
fun EarlierClassesRow(toTell: Int, open: () -> Unit) {
    Surface(onClick = open, color = Palette.paper, shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, Palette.line)) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.earlier_classes), style = MaterialTheme.typography.titleMedium)
                if (toTell > 0) Text(stringResource(R.string.to_tell_about, toTell), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
            }
            Chevron()
        }
    }
}

/** The student's classes of the last seven days, newest first, each to check in to, to say how it went ([say]), or to change
 *  what was said. One they did not come to just stays as it is. */
@Composable
fun EarlierClassesPage(vm: AppViewModel, classes: List<RecentClass>, say: (RecentClass) -> Unit, back: () -> Unit) {
    BackHandler(onBack = back)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column {
                BackHeader(stringResource(R.string.earlier_classes), back)
                Text(stringResource(R.string.last_days), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
            }
        }
        if (vm.sendError != null) item { SendError(vm) }
        items(classes, key = { it.id }) { EarlierClass(vm, it) { say(it) } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EarlierClass(vm: AppViewModel, c: RecentClass, say: () -> Unit) {
    val (s, said) = c.session to (c.said != null)
    val added = if (said) vm.posesAdded(s) else 0
    SectionCard {
        Column {
            Text(s.batch.name, style = MaterialTheme.typography.titleMedium)
            Text(momentLabel(s.startsAt), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
            when {
                added > 0 -> Text(pluralStringResource(R.plurals.poses_added, added, LocalTeacher.current, added), style = MaterialTheme.typography.bodyMedium)
                said -> Text(stringResource(R.string.told_teacher, LocalTeacher.current), style = MaterialTheme.typography.bodyMedium, color = Palette.moss)
                s.checkedIn -> Text(stringResource(R.string.you_were_there), style = MaterialTheme.typography.bodyMedium, color = Palette.moss)
            }
            if (vm.afterNotSent(s.id)) NotSent()
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            when {
                said -> LesserButton(stringResource(R.string.change), Modifier, onClick = say)
                s.checkedIn -> {
                    Button(onClick = say, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.tell_teacher, LocalTeacher.current)) }
                    if (vm.canTakeBack(c)) TextButton(onClick = { vm.cameTo(c, false) }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.undo)) }
                }
                else -> {
                    LesserButton(stringResource(R.string.i_was_there), Modifier) { vm.cameTo(c, true) }
                    if (c.id !in vm.classesAside) {
                        TextButton(onClick = { vm.putAside(c.id) }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.not_this_time)) }
                    }
                }
            }
        }
    }
}
