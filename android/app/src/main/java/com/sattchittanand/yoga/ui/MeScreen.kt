package com.sattchittanand.yoga.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.Limits
import com.sattchittanand.yoga.Note
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.User
import com.sattchittanand.yoga.formatPhone

/** What opens from the Me tab, each on a page of its own. */
private enum class MePage { ABOUT, NOTES, FEEDBACK, PASSWORD }

/** The student: their photo, batch and tag, what the teacher may know of them, and the app's own few settings. */
@Composable
fun MeScreen(vm: AppViewModel, onLanguage: (String) -> Unit) {
    val user = vm.user ?: return
    var page by rememberSaveable { mutableStateOf<MePage?>(null) }
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    val back = { page = null }
    when (page) {
        MePage.ABOUT -> return IntakeScreen(vm, back)
        MePage.NOTES -> return HealthNotes(vm, back)
        MePage.FEEDBACK -> return SendFeedback(vm, back)
        MePage.PASSWORD -> return ChangePassword(vm, back)
        null -> Unit
    }
    LaunchedEffect(Unit) { vm.readIntakeQuietly() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            OwnPhoto(vm, user, 100.dp)
            Spacer(Modifier.height(12.dp))
            Text(user.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(formatPhone(user.phone), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        }
        BatchAndTag(vm, user)
        val answered = vm.intake != null
        if (vm.intakeRead && !answered) AboutYou { page = MePage.ABOUT }
        val language = LANGUAGES.firstOrNull { it.first == vm.prefs.lang }?.second.orEmpty()
        ListCard(
            if (answered) ({ ListRow(Icons.Filled.Info, stringResource(R.string.intake_title), stringResource(R.string.about_short)) { page = MePage.ABOUT } }) else null,
            { ListRow(Icons.Filled.NoteAlt, stringResource(R.string.memory_title), vm.notes.size.takeIf { it > 0 }?.toString().orEmpty()) { page = MePage.NOTES } },
            if (vm.home?.batch != null) ({ ListRow(Icons.Filled.Notifications, stringResource(R.string.class_reminder), reminderLabel(vm)) { sheet = "reminder" } }) else null,
            { ListRow(Icons.Filled.Language, stringResource(R.string.language), language) { sheet = "language" } },
            { ListRow(Icons.Filled.Feedback, stringResource(R.string.send_feedback)) { page = MePage.FEEDBACK } },
            { ListRow(Icons.Filled.Key, stringResource(R.string.change_password)) { page = MePage.PASSWORD } },
            { ListRow(Icons.AutoMirrored.Filled.Logout, stringResource(R.string.logout), onClick = vm::logout) },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Filled.Lock, null, Modifier.padding(top = 2.dp).size(18.dp), tint = Palette.muted)
            Text(stringResource(R.string.privacy, LocalTeacher.current), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        }
    }
    when (sheet) {
        "reminder" -> ReminderSheet(vm) { sheet = null }
        "language" -> Sheet(stringResource(R.string.language), { sheet = null }) {
            Choices(LANGUAGES.map { it.second }, LANGUAGES.indexOfFirst { it.first == vm.prefs.lang }) { i ->
                sheet = null
                if (LANGUAGES[i].first != vm.prefs.lang) onLanguage(LANGUAGES[i].first)
            }
        }
    }
}

/** The student's batch, with when it meets, and the tag the teacher has given them, if any: its name is the studio's own,
 *  from its curricula. While the teacher has yet to place them, the batch they asked for. */
@Composable
private fun BatchAndTag(vm: AppViewModel, user: User) {
    val home = vm.home
    val batch = home?.batch ?: home?.studio?.batch(user.preferredBatch).takeIf { user.isWaiting }
    if (batch == null && !user.isWaiting) return
    SectionCard(tint = Palette.mossLight) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                val asked = home?.batch == null
                Text(if (batch == null) stringResource(R.string.pending_title, LocalTeacher.current) else if (asked) stringResource(R.string.waiting_asked, batch.name) else batch.name,
                    style = MaterialTheme.typography.titleMedium)
                if (batch != null) batchTimeLines(batch).forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
            user.tag?.let { Pill(vm.curricula?.find(it)?.name ?: it, Palette.saffronLight, Palette.ink) }
        }
    }
}

private val ASKED = listOf(Icons.Filled.Cake to R.string.age, Icons.Filled.Straighten to R.string.height, Icons.Filled.MonitorWeight to R.string.weight,
    Icons.Filled.Restaurant to R.string.food, Icons.Filled.Healing to R.string.pain, Icons.Filled.SelfImprovement to R.string.poses)

/** For a student who has told nothing about themselves yet: what the teacher would like to know, and the way to tell. */
@Composable
private fun AboutYou(open: () -> Unit) {
    SectionCard(tint = Palette.saffronLight) {
        Column {
            Text(stringResource(R.string.intake_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.about_you_help, LocalTeacher.current), style = MaterialTheme.typography.bodyMedium)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ASKED.chunked(if (largeFont()) 3 else 6).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    row.forEach { (icon, words) ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.size(44.dp).background(Palette.paper, CircleShape), contentAlignment = Alignment.Center) {
                                Icon(icon, null, Modifier.size(23.dp), tint = Palette.rust)
                            }
                            WholeWords(stringResource(words), Modifier.fillMaxWidth(), MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
        Button(onClick = open, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.add_details)) }
    }
}

/** A page that opens from the Me tab: its title with an arrow back, and what it is for. */
@Composable
private fun Page(title: String, back: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = back)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BackHeader(title, back)
        content()
    }
}

/** What the student would have the studio do better. */
@Composable
private fun SendFeedback(vm: AppViewModel, back: () -> Unit) {
    var feedback by rememberSaveable { mutableStateOf("") }
    val thanks = stringResource(R.string.feedback_thanks)
    Page(stringResource(R.string.send_feedback), back) {
        Text(stringResource(R.string.feedback_help, LocalTeacher.current), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        LimitedField(feedback, { feedback = it }, Limits.FEEDBACK, placeholder = { Text(stringResource(R.string.feedback_hint)) }, minLines = 4)
        val sending = vm.saving("feedback")
        Button(onClick = { if (!sending) vm.sendFeedback(feedback, thanks, back) }, enabled = feedback.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            SavingLabel(stringResource(R.string.send), sending)
        }
    }
}

/** The student's own new password: the current one, then the new one twice. */
@Composable
fun ChangePassword(vm: AppViewModel, back: () -> Unit) {
    var current by rememberSaveable { mutableStateOf("") }
    var new by rememberSaveable { mutableStateOf("") }
    var again by rememberSaveable { mutableStateOf("") }
    val changed = stringResource(R.string.password_changed)
    val differ = again.isNotEmpty() && again != new
    Page(stringResource(R.string.change_password), back) {
        PasswordField(current, { current = it }, R.string.current_password)
        PasswordField(new, { new = it }, R.string.new_password_box)
        PasswordField(again, { again = it }, R.string.new_password_again, if (differ) R.string.passwords_differ else null)
        val saving = vm.saving("password")
        Button(onClick = { if (!saving) vm.changePassword(current, new, changed, back) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            enabled = current.isNotEmpty() && new.length >= Limits.PASSWORD_MIN && again == new) {
            SavingLabel(stringResource(R.string.save), saving)
        }
    }
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, label: Int, problem: Int? = null) {
    OutlinedTextField(
        value, onChange, label = { Text(stringResource(label)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), isError = problem != null,
        shape = MaterialTheme.shapes.small, colors = fieldColors(),
        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        supportingText = if (problem == null) null else ({ Text(stringResource(problem)) }),
    )
}

/** The student's health notes, kept on this phone: written here, or saved by the companion ("Remember that…"). */
@Composable
private fun HealthNotes(vm: AppViewModel, back: () -> Unit) {
    var draft by rememberSaveable { mutableStateOf("") }
    // The note waiting for "Share" in the dialog. Not saveable: a note is not, and the dialog can simply be asked again.
    var sharing by remember { mutableStateOf<Note?>(null) }
    val sharedDone = stringResource(R.string.shared_note, LocalTeacher.current)
    sharing?.let { note ->
        AlertDialog(
            onDismissRequest = { sharing = null },
            title = { Text(stringResource(R.string.share_confirm_title, LocalTeacher.current)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("“${note.text}”", style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.share_confirm_body, LocalTeacher.current), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                }
            },
            confirmButton = { TextButton(onClick = { vm.shareNote(note, sharedDone); sharing = null }) { Text(stringResource(R.string.share)) } },
            dismissButton = { TextButton(onClick = { sharing = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    Page(stringResource(R.string.memory_title), back) {
        Text(stringResource(R.string.notes_help, LocalTeacher.current), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        vm.notes.forEach { note ->
            SectionCard {
                Text(note.text, style = MaterialTheme.typography.bodyLarge)
                Text(dayLabel(note.savedAt), style = MaterialTheme.typography.labelMedium, color = Palette.muted)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.weight(1f)) {
                        if (note.sharedId != null) {
                            Pill("✓ " + stringResource(R.string.shared_note, LocalTeacher.current))
                        } else {
                            TextButton(onClick = { sharing = note }, contentPadding = PaddingValues(horizontal = 0.dp)) {
                                Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.share_note, LocalTeacher.current))
                            }
                        }
                    }
                    TextButton(onClick = { vm.forgetNote(note) }) { Text(stringResource(R.string.forget_note), color = Palette.muted) }
                }
            }
        }
        LimitedField(draft, { draft = it }, Limits.HEALTH_NOTE, placeholder = { Text(stringResource(R.string.note_hint)) }, minLines = 2)
        Button(onClick = { vm.addNote(draft); draft = "" }, enabled = draft.isNotBlank(), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.save)) }
    }
}
