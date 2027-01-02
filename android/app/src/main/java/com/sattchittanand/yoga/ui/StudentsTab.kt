package com.sattchittanand.yoga.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.Limits
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.Student
import com.sattchittanand.yoga.active
import com.sattchittanand.yoga.deactivated
import com.sattchittanand.yoga.formatPhone
import com.sattchittanand.yoga.matches
import com.sattchittanand.yoga.pickedOr
import java.text.Collator

/** The students, by name: those in the class or, apart, those deactivated, with a search over either. Whoever waits for a
 *  batch is on top, a tap from being placed; the button by the title invites new ones. */
@Composable
fun StudentsTab(vm: AppViewModel, pages: Pages) {
    LaunchedEffect(Unit) { vm.loadStudents() }
    var away by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var inviting by rememberSaveable { mutableStateOf(false) }
    var placing by rememberSaveable { mutableStateOf<Int?>(null) }
    val byName = Collator.getInstance(locale()).let { order -> Comparator<Student> { a, b -> order.compare(a.user.name, b.user.name) } }
    val open = { s: Student -> pages.open(What.STUDENT, s.user.id) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TabHeader(stringResource(R.string.tab_students)) { RoundButton(Icons.Filled.PersonAdd, stringResource(R.string.invite_students)) { inviting = true } }
        if (vm.students.isEmpty()) {
            if (vm.busy || vm.error != null) Waiting(vm, vm::loadStudents, Modifier.fillMaxWidth()) else Text(stringResource(R.string.no_students), color = Palette.muted)
            return@Column
        }
        val (gone, here) = vm.students.partition { it.deactivated }
        Segments(listOf(stringResource(R.string.active_count, here.count { it.active }), stringResource(R.string.deactivated_count, gone.size)), if (away) 1 else 0) { away = it == 1 }
        SearchField(query, { query = it }, stringResource(R.string.search_students))
        val found = (if (away) gone else here).filter { query.isBlank() || it.user.matches(query) }.sortedWith(byName)
        val (waiting, listed) = found.partition { it.user.isWaiting }
        waiting.forEach { s -> key(s.user.id) { WaitingStudent(vm, s, { placing = s.user.id }) { open(s) } } }
        if (listed.isNotEmpty()) ListCard(*listed.map { s -> @Composable { StudentRow(vm, s) { open(s) } } }.toTypedArray())
        if (found.isEmpty()) Text(stringResource(if (query.isNotBlank()) R.string.no_student_found else if (away) R.string.no_deactivated else R.string.no_students), color = Palette.muted)
        if (away && gone.isNotEmpty()) Hint(Icons.Filled.Info, stringResource(R.string.deactivated_help))
    }
    if (inviting) InviteSheet(vm) { inviting = false }
    vm.students.firstOrNull { it.user.id == placing }?.let { PlaceSheet(vm, it) { placing = null } }
}

/** One who waits for a batch, with the one they asked for. */
@Composable
private fun WaitingStudent(vm: AppViewModel, s: Student, place: () -> Unit, open: () -> Unit) {
    val asked = vm.teacherHome?.batch(s.user.preferredBatch)?.info?.name
    TapCard(open, tint = Palette.saffronLight) {
        ProfilePhoto(vm.photos.of(s.user), 48.dp)
        Column(Modifier.weight(1f)) {
            Text(s.user.name, style = MaterialTheme.typography.titleMedium)
            Text(if (asked == null) stringResource(R.string.asked_for_none) else stringResource(R.string.asked_for, asked), style = MaterialTheme.typography.bodyMedium)
        }
        val whom = stringResource(R.string.place_student, s.user.name)
        Button(place, Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.place), Modifier.clearAndSetSemantics { contentDescription = whom }, style = MaterialTheme.typography.labelLarge) }
    }
}

/** A student in the list: photo, name, number, batch and, if there is one, tag; or since when they are deactivated. */
@Composable
private fun StudentRow(vm: AppViewModel, s: Student, open: () -> Unit) {
    val batch = vm.teacherHome?.batch(s.user.batch)?.info?.name.orEmpty()
    val tag = vm.curricula?.find(s.user.tag)?.name
    val number = @Composable { modifier: Modifier -> Text(formatPhone(s.user.phone), modifier, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp), color = Palette.muted) }
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = open).heightIn(min = 64.dp).padding(vertical = 6.dp).alpha(if (s.deactivated) 0.75f else 1f),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ProfilePhoto(vm.photos.of(s.user), 46.dp, grey = s.deactivated)
        if (largeFont()) {
            Column(Modifier.weight(1f)) {
                Text(s.user.name, style = MaterialTheme.typography.titleMedium)
                number(Modifier)
                if (s.deactivated) Since(s)
                else FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { BatchOf(batch); tag?.let { Tag(it) } }
            }
        } else {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(s.user.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    if (s.deactivated) Since(s) else BatchOf(batch)
                }
                Row(Modifier.heightIn(min = 22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    number(Modifier.weight(1f))
                    if (!s.deactivated) tag?.let { Tag(it) }
                }
            }
        }
    }
}

@Composable
private fun BatchOf(name: String) = Text(name, Modifier.widthIn(max = 130.dp), style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp), textAlign = TextAlign.End)

@Composable
private fun Since(s: Student) {
    s.user.statusSince?.let { Text(stringResource(R.string.since, shortDay(it)), style = MaterialTheme.typography.bodyMedium, color = Palette.muted) }
}

/** A student's tag, the level the teacher has noted for them. */
@Composable
fun Tag(name: String) = Pill(name, Palette.saffronLight, Palette.ink)

// ---------- inviting, placing ----------

/** The group code, which a new student signs up with, and the invite that carries it. */
@Composable
private fun InviteSheet(vm: AppViewModel, close: () -> Unit) {
    val context = LocalContext.current
    var asking by rememberSaveable { mutableStateOf(false) }
    val making = vm.saving("group-code")
    LaunchedEffect(Unit) { vm.error = null }
    Sheet(stringResource(R.string.invite_students), close) {
        Column {
            Text(stringResource(R.string.group_code_label), style = MaterialTheme.typography.labelMedium, color = Palette.muted)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically) {
                Text(vm.teacherHome?.settings?.groupCode ?: "–", style = MaterialTheme.typography.displaySmall.copy(letterSpacing = 6.sp), color = Palette.moss)
                TextButton(onClick = { if (!making) asking = true }) {
                    Icon(Icons.Filled.Refresh, null, Modifier.padding(end = 6.dp))
                    SavingLabel(stringResource(R.string.new_code), making)
                }
            }
            Text(stringResource(R.string.group_code_teacher), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        }
        vm.error?.let { Text(errorText(it), color = Palette.danger) }
        WideButton(stringResource(R.string.send_invite), { vm.shareInvite { shareText(context, it) } }, saving = vm.saving("invite"), icon = Icons.AutoMirrored.Filled.Send)
    }
    if (asking) Ask(stringResource(R.string.new_code_ask), stringResource(R.string.new_code_why), stringResource(R.string.new_code), { asking = false }) { vm.newGroupCode() }
}

/** A student's batch, chosen with a note for the teacher's own records: for one who waits, the batch they asked for is
 *  chosen already; for one deactivated, placing them activates them. The sheet stays until it is saved, so a move that
 *  fails can be sent again. */
@Composable
fun PlaceSheet(vm: AppViewModel, s: Student, close: () -> Unit) {
    val batches = vm.teacherHome?.batches.orEmpty()
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    val chosen = pickedOr(picked, batches.map { it.info.key }, s.user.batch ?: vm.teacherHome?.batch(s.user.preferredBatch)?.info?.key)
    val name = batches.firstOrNull { it.info.key == chosen }?.info?.name
    val first = s.user.name.substringBefore(' ')
    val saving = vm.saving("place:${s.user.id}")
    LaunchedEffect(Unit) { vm.error = null }
    Sheet(stringResource(if (s.deactivated) R.string.activate_student else if (s.active) R.string.move_student else R.string.place_student, first), { if (!saving) close() }) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            batches.forEach { b -> Option(b.info.name, batchTimeLabel(b.info).orEmpty(), chosen == b.info.key) { picked = b.info.key } }
        }
        LimitedField(note, { note = it }, Limits.BATCH_NOTE, placeholder = { Text(stringResource(R.string.batch_note)) }, maxLines = 3)
        vm.error?.let { Text(errorText(it), color = Palette.danger) }
        val action = if (s.active) R.string.move_to else R.string.place_in
        WideButton(if (name == null) stringResource(R.string.choose_batch) else stringResource(action, name), { chosen?.let { vm.placeStudent(s.user.id, it, note, close) } },
            enabled = name != null && !(s.active && chosen == s.user.batch), saving = saving)
    }
}
