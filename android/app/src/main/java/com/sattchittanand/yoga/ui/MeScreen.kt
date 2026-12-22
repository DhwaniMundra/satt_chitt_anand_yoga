package com.sattchittanand.yoga.ui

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.Limits
import com.sattchittanand.yoga.Note
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.User
import com.sattchittanand.yoga.formatPhone

@Composable
fun MeScreen(vm: AppViewModel, onLanguage: (String) -> Unit) {
    val user = vm.user ?: return
    var feedback by rememberSaveable { mutableStateOf("") }
    var aboutMe by rememberSaveable { mutableStateOf(false) }
    if (aboutMe) return IntakeScreen(vm) { aboutMe = false }
    val thanks = stringResource(R.string.feedback_thanks)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(user.name, style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(formatPhone(user.phone), color = Palette.muted)
            Pill(stringResource(R.string.role_student))
        }

        BatchAndTag(vm, user)
        ClassTimesCard(vm) // the classes in the phone's calendar, and the reminder before each

        OutlinedButton(onClick = { aboutMe = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.about_me, LocalTeacher.current)) }

        HealthNotes(vm)

        Label(stringResource(R.string.language))
        LanguageChips(vm.prefs.lang, onLanguage)

        SectionCard {
            Text(stringResource(R.string.feedback_title), style = MaterialTheme.typography.titleMedium)
            LimitedField(feedback, { feedback = it }, Limits.FEEDBACK, placeholder = { Text(stringResource(R.string.feedback_hint)) }, minLines = 3)
            val sending = vm.saving("feedback")
            Button(onClick = { if (!sending) vm.sendFeedback(feedback, thanks) { feedback = "" } }, enabled = feedback.isNotBlank()) {
                SavingLabel(stringResource(R.string.send), sending)
            }
        }

        ChangePassword(vm)
        OutlinedButton(onClick = vm::logout, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.logout)) }
        Spacer(Modifier.height(8.dp))
    }
}

/** The student's place in the studio, as the teacher has set it: the batch, with when it meets (or, while the teacher
 *  has yet to place them, the batch they asked for), and the tag, the level the teacher has noted for them, with since
 *  when. The tag's name is the studio's own, from its curricula; the student sees it and cannot change it. */
@Composable
private fun BatchAndTag(vm: AppViewModel, user: User) {
    val teacher = LocalTeacher.current
    val home = vm.home
    SectionCard(tint = Palette.mossLight) {
        val batch = home?.batch
        if (batch != null) {
            Column {
                Text(stringResource(R.string.your_batch, batch.name), style = MaterialTheme.typography.titleMedium, color = Palette.moss)
                batchTimeLines(batch).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.muted) }
            }
        } else if (user.isWaiting) {
            Column {
                Text(stringResource(R.string.pending_title, teacher), style = MaterialTheme.typography.titleMedium, color = Palette.moss)
                home?.studio?.batch(user.preferredBatch)?.let { asked ->
                    Text(stringResource(R.string.waiting_asked, asked.name), style = MaterialTheme.typography.bodyMedium)
                    batchTimeLines(asked).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.muted) }
                }
            }
        }
        if (batch != null || user.isWaiting) HorizontalDivider(color = Palette.line)
        Label(stringResource(R.string.your_tag, teacher))
        val tag = user.tag
        if (tag == null) {
            Text(stringResource(R.string.tag_none_yet, teacher), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Pill(vm.curricula?.find(tag)?.name ?: tag, Palette.saffronLight, Palette.saffron)
                user.tagSince?.let { Text(stringResource(R.string.since, dayLabel(it, midSentence = true)), style = MaterialTheme.typography.labelMedium, color = Palette.muted) }
            }
            Text(stringResource(R.string.tag_help, teacher), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        }
    }
}

/** The student's own new password: the current one, then the new one twice. Folded away until asked for. */
@Composable
private fun ChangePassword(vm: AppViewModel) {
    var open by rememberSaveable { mutableStateOf(false) }
    if (!open) return OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.change_password)) }
    var current by rememberSaveable { mutableStateOf("") }
    var new by rememberSaveable { mutableStateOf("") }
    var again by rememberSaveable { mutableStateOf("") }
    val changed = stringResource(R.string.password_changed)
    val differ = again.isNotEmpty() && again != new
    SectionCard {
        Text(stringResource(R.string.change_password), style = MaterialTheme.typography.titleMedium)
        PasswordField(current, { current = it }, R.string.current_password)
        PasswordField(new, { new = it }, R.string.password)
        PasswordField(again, { again = it }, R.string.new_password_again, if (differ) R.string.passwords_differ else null)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val saving = vm.saving("password")
            Button(onClick = { if (!saving) vm.changePassword(current, new, changed) { open = false } },
                enabled = current.isNotEmpty() && new.length >= Limits.PASSWORD_MIN && again == new) {
                SavingLabel(stringResource(R.string.save), saving)
            }
            TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) }
        }
    }
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, label: Int, problem: Int? = null) {
    OutlinedTextField(
        value, onChange, label = { Text(stringResource(label)) }, singleLine = true, modifier = Modifier.fillMaxWidth(), isError = problem != null,
        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        supportingText = if (problem == null) null else ({ Text(stringResource(problem)) }),
    )
}

/** The student's health notes, kept on this phone: written here, or saved by the companion ("Remember that…"). */
@Composable
private fun HealthNotes(vm: AppViewModel) {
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

    Label(stringResource(R.string.memory_title))
    SectionCard {
        Text(stringResource(R.string.privacy, LocalTeacher.current), style = MaterialTheme.typography.bodyMedium, color = Palette.moss)
        if (vm.notes.isEmpty()) Text(stringResource(R.string.memory_empty, LocalTeacher.current), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        vm.notes.forEach { note ->
            HorizontalDivider(color = Palette.line)
            Text(note.text, style = MaterialTheme.typography.bodyLarge)
            Text(dayLabel(note.savedAt), style = MaterialTheme.typography.labelMedium, color = Palette.muted)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (note.sharedId != null) {
                    Pill("✓ " + stringResource(R.string.shared_note, LocalTeacher.current))
                } else {
                    TextButton(onClick = { sharing = note }, contentPadding = PaddingValues(horizontal = 0.dp)) {
                        Icon(Icons.AutoMirrored.Filled.Send, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.share_note, LocalTeacher.current))
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { vm.forgetNote(note) }) { Text(stringResource(R.string.forget_note), color = Palette.muted) }
            }
        }
        HorizontalDivider(color = Palette.line)
        LimitedField(draft, { draft = it }, Limits.HEALTH_NOTE, placeholder = { Text(stringResource(R.string.note_hint)) }, minLines = 2)
        Button(onClick = { vm.addNote(draft); draft = "" }, enabled = draft.isNotBlank()) { Text(stringResource(R.string.save)) }
    }
}
