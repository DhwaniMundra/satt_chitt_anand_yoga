package com.sattchittanand.yoga.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.BatchForm
import com.sattchittanand.yoga.BatchLink
import com.sattchittanand.yoga.ClassSession
import com.sattchittanand.yoga.Limits
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.Student
import com.sattchittanand.yoga.WEEKDAYS
import com.sattchittanand.yoga.active
import com.sattchittanand.yoga.classNear
import com.sattchittanand.yoga.deleteBatch
import com.sattchittanand.yoga.limitedTo
import com.sattchittanand.yoga.moves
import com.sattchittanand.yoga.saveBatch
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle

/** The studio's batches, each on a small card that opens it, and the class group's link. Days and times are India's. */
@Composable
fun BatchesTab(vm: AppViewModel, pages: Pages) {
    val home = vm.teacherHome ?: return Waiting(vm, vm::refresh)
    LaunchedEffect(Unit) { if (vm.students.isEmpty() && !vm.busy) vm.loadStudents() }
    var groupLink by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TabHeader(stringResource(R.string.tab_batches)) { NewButton(stringResource(R.string.new_batch)) { pages.open(What.NEW_BATCH) } }
        if (home.batches.isEmpty()) Text(stringResource(R.string.no_batches), color = Palette.muted)
        home.batches.forEach { b -> BatchCard(vm, b, vm.students.filter { it.active && it.user.batch == b.info.key }) { pages.open(What.BATCH, key = b.info.key) } }
        val set = home.settings.groupLink
        ListCard({
            ListRow(Icons.Filled.Groups, stringResource(R.string.group_link), set?.removePrefix("https://")?.substringBefore('/') ?: stringResource(R.string.not_set)) { groupLink = true }
        })
    }
    if (groupLink) GroupLinkSheet(vm, home.settings.groupLink.orEmpty()) { groupLink = false }
}

/** What makes a new one of what the tab lists, beside its title. */
@Composable
fun NewButton(words: String, onClick: () -> Unit) {
    Button(onClick, Modifier.heightIn(min = 48.dp), contentPadding = ButtonDefaults.ButtonWithIconContentPadding) {
        Icon(Icons.Filled.Add, null)
        Text(words, Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun BatchCard(vm: AppViewModel, b: BatchLink, students: List<Student>, open: () -> Unit) {
    TapCard(open) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val time = b.info.start?.let { dateFormat("h:mm a").format(it) }.orEmpty()
            if (largeFont()) Column { BatchName(b); BatchTime(time) }
            else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Box(Modifier.weight(1f)) { BatchName(b) }; BatchTime(time) }
            WeekDays(b.info.days, 30)
            if (abroad()) batchTimeLines(b.info).firstOrNull()?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.muted) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Faces(vm, students)
                Text(studentsCount(b.students ?: students.size), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
            }
        }
        Chevron()
    }
}

@Composable
private fun BatchName(b: BatchLink) = Text(b.info.name, style = MaterialTheme.typography.titleLarge)

@Composable
private fun BatchTime(time: String) = Text(if (abroad() && time.isNotEmpty()) "$time IST" else time, style = MaterialTheme.typography.titleMedium, color = Palette.moss)

/** Whether this phone's clock is not India's. */
private fun abroad() = Instant.now().let { ZoneId.systemDefault().rules.getOffset(it) != IST.rules.getOffset(it) }

/** The week as seven letters, the days of [on] filled in, each [size] dp across. With [toggle], a day is taken or let go
 *  by a tap. */
@Composable
private fun WeekDays(on: List<String>, size: Int, toggle: ((String) -> Unit)? = null) {
    val locale = locale()
    val spoken = WEEKDAYS.filterKeys { it in on }.values.joinToString(", ") { it.getDisplayName(TextStyle.FULL, locale) }
    Row(if (toggle == null) Modifier.clearAndSetSemantics { contentDescription = spoken } else Modifier.fillMaxWidth(),
        horizontalArrangement = if (toggle == null) Arrangement.spacedBy(5.dp) else Arrangement.SpaceBetween) {
        WEEKDAYS.forEach { (key, day) ->
            val chosen = key in on
            val name = day.getDisplayName(TextStyle.FULL, locale)
            val tap = toggle?.let { Modifier.clip(CircleShape).toggleable(chosen, role = Role.Checkbox) { it(key) }.semantics { contentDescription = name } } ?: Modifier
            Box(Modifier.weight(1f, fill = false).then(tap).heightIn(min = if (toggle == null) size.dp else 48.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.widthIn(max = size.dp).fillMaxWidth().aspectRatio(1f).background(if (chosen) Palette.moss else Palette.line.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    FitText(day.getDisplayName(TextStyle.NARROW, locale), if (toggle == null) Modifier else Modifier.clearAndSetSemantics { },
                        MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
                        if (chosen) Color.White else Palette.muted)
                }
            }
        }
    }
}

/** The class group's link, which students open from their Today tab. */
@Composable
private fun GroupLinkSheet(vm: AppViewModel, now: String, close: () -> Unit) {
    var link by rememberSaveable { mutableStateOf(now) }
    val saved = stringResource(R.string.saved)
    LaunchedEffect(Unit) { vm.error = null }
    Sheet(stringResource(R.string.group_link), close) {
        Text(stringResource(R.string.group_link_help), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        LinkField(link, { link = it; vm.error = null }, stringResource(R.string.group_link), null, vm.error)
        WideButton(stringResource(R.string.save), { vm.saveGroupLink(link, saved, close) }, enabled = link.trim() != now, saving = vm.saving("group-link"))
    }
}

// ---------- one batch ----------

private val FormSaver = Saver<BatchForm, String>(save = { it.saved() }, restore = { BatchForm.restore(it) })

/** A batch to see and change, or a new one ([batch] null): its name, days, start, length and everyday link, and its
 *  students. Nothing changes until Save, and leaving before it asks first. */
@Composable
fun BatchPage(vm: AppViewModel, batch: BatchLink?, pages: Pages) {
    val before = batch?.let(BatchForm::of)
    var form by rememberSaveable(stateSaver = FormSaver) { mutableStateOf(before ?: BatchForm()) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var showing by rememberSaveable { mutableStateOf(false) }
    val changed = form != (before ?: BatchForm())
    val leave = leaving(changed, pages::back)
    val saving = vm.saving("batch")
    val saved = stringResource(if (batch == null) R.string.batch_added else R.string.saved)
    val students = vm.students.filter { it.active && it.user.batch == batch?.info?.key }
    val change = { to: BatchForm -> form = to; vm.error = null }
    LaunchedEffect(Unit) { vm.error = null }
    OpenedPage(batch?.info?.name ?: stringResource(R.string.new_batch), leave, foot = {
        WideButton(stringResource(R.string.save), { vm.saveBatch(batch?.info?.key, form.changes(before), saved, pages::back) }, enabled = form.complete && changed, saving = saving)
        if (batch != null) {
            if (vm.teacherHome?.batches.orEmpty().size > 1) {
                WideTextButton(stringResource(R.string.delete_batch), { deleting = true }, saving = vm.saving("batch-delete"), icon = Icons.Filled.Delete, color = Palette.danger)
            } else Hint(Icons.Filled.Info, stringResource(R.string.only_batch))
        }
    }) {
        OutlinedTextField(form.name, { change(form.copy(name = it.limitedTo(Limits.NAME))) }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.batch_name)) },
            singleLine = true, shape = MaterialTheme.shapes.small, colors = fieldColors())
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PartTitle(stringResource(R.string.days))
            WeekDays(form.days, 42) { change(form.toggled(it)) }
        }
        TimeAndLength(form.time, { change(form.copy(time = it)) }, form.minutes) { change(form.copy(minutes = it)) }
        LinkField(form.link, { change(form.copy(link = it)) }, stringResource(R.string.meet_link), MEET_EXAMPLE, vm.error?.takeIf { it == "bad_meet_link" })
        if (batch != null) {
            if (students.isNotEmpty()) {
                TapCard({ showing = true }) {
                    Faces(vm, students, 40.dp)
                    Text(studentsCount(students.size), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Chevron()
                }
            }
            if (form.days != before?.days || form.time != before.time || form.minutes != before.minutes) Hint(Icons.Filled.Info, stringResource(R.string.batch_change_help))
        }
    }
    if (showing) StudentsSheet(vm, studentsCount(students.size), students, { showing = false }) { pages.open(What.STUDENT, it) }
    if (batch != null && deleting) DeleteBatchSheet(vm, batch, students, pages::back) { deleting = false }
}

// ---------- deleting one ----------

/** Deletes a batch once each of its students has another: all the same one, or each their own. Says first when a class of
 *  it is near, which its students would then no longer see. */
@Composable
private fun DeleteBatchSheet(vm: AppViewModel, batch: BatchLink, students: List<Student>, deleted: () -> Unit, close: () -> Unit) {
    val others = vm.teacherHome?.batches.orEmpty().filter { it.info.key != batch.info.key }
    var all by rememberSaveable { mutableStateOf(others.firstOrNull()?.info?.key) }
    var each by rememberSaveable { mutableStateOf(mapOf<Int, String>()) }
    val now = rememberNow()
    val open = others.map { it.info.key }
    val moves = moves(students.map { it.user.id }, all?.takeIf { it in open }, each.filterValues { it in open })
    val saving = vm.saving("batch-delete")
    val words = stringResource(R.string.batch_deleted)
    LaunchedEffect(Unit) { vm.error = null }
    Sheet(stringResource(R.string.delete_ask, batch.info.name), { if (!saving) close() }) {
        if (students.isNotEmpty()) {
            vm.teacherHome?.classNear(batch.info.key, now)?.let { ClassNear(it, now) }
            Text(pluralStringResource(R.plurals.where_to, students.size, students.size), style = MaterialTheme.typography.bodyLarge)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                others.forEach { b -> Option(b.info.name, batchTimeLabel(b.info).orEmpty(), all == b.info.key) { all = b.info.key } }
                if (students.size > 1) Option(stringResource(R.string.each_their_own), "", all == null) { all = null }
            }
            if (all == null) students.forEach { s -> ChooseFor(vm, s, others, each[s.user.id]) { each = each + (s.user.id to it) } }
        }
        Hint(Icons.Filled.History, stringResource(R.string.delete_batch_keeps))
        vm.error?.let { Text(errorText(it), color = Palette.danger) }
        WideButton(if (students.isEmpty()) stringResource(R.string.delete_batch) else pluralStringResource(R.plurals.move_and_delete, students.size, students.size),
            { moves?.let { vm.deleteBatch(batch.info.key, it, words, deleted) } }, enabled = moves != null, saving = saving, color = Palette.danger)
        WideTextButton(stringResource(R.string.cancel), { if (!saving) close() })
    }
}

/** That the batch has a class under way, or within two hours. */
@Composable
private fun ClassNear(s: ClassSession, now: Instant) {
    SectionCard(tint = Palette.saffronLight) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.Schedule, null, tint = Palette.rust)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(if (s.startsAt <= now) stringResource(R.string.class_on_now, timeLabel(s.endsAt))
                    else stringResource(R.string.class_soon, timeLabel(s.startsAt), stringResource(R.string.in_time, untilLabel(now, s.startsAt))), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.better_after), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** One of several to choose from, one under another: [name], and [line] in smaller words. */
@Composable
fun Option(name: String, line: String, chosen: Boolean, pick: () -> Unit) {
    Surface(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).selectable(chosen, role = Role.RadioButton, onClick = pick), shape = MaterialTheme.shapes.small,
        color = if (chosen) Palette.mossLight else Palette.paper, border = BorderStroke(1.5.dp, if (chosen) Palette.moss else Palette.edge)) {
        Row(Modifier.heightIn(min = 60.dp).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            RadioButton(chosen, null, colors = RadioButtonDefaults.colors(selectedColor = Palette.moss, unselectedColor = Palette.muted))
            Column {
                Text(name, style = MaterialTheme.typography.titleMedium)
                if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** A student of the batch, and the batch they go to. */
@Composable
private fun ChooseFor(vm: AppViewModel, s: Student, others: List<BatchLink>, chosen: String?, pick: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ProfilePhoto(vm.photos.of(s.user), 40.dp)
        Text(s.user.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Box {
            OutlinedButton({ open = true }, Modifier.widthIn(max = 180.dp).heightIn(min = 48.dp), border = BorderStroke(1.dp, if (chosen == null) Palette.rust else Palette.edge),
                contentPadding = ButtonDefaults.TextButtonContentPadding) {
                Text(others.firstOrNull { it.info.key == chosen }?.info?.name ?: stringResource(R.string.choose_batch), Modifier.weight(1f, fill = false))
                Icon(Icons.Filled.ExpandMore, null, Modifier.size(20.dp))
            }
            DropdownMenu(open, { open = false }, containerColor = Palette.paper) {
                others.forEach { b -> DropdownMenuItem({ Text(b.info.name) }, { open = false; pick(b.info.key) }) }
            }
        }
    }
}
