package com.sattchittanand.yoga.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.ClassSession
import com.sattchittanand.yoga.Intake
import com.sattchittanand.yoga.Limits
import com.sattchittanand.yoga.OpenCard
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.Student
import com.sattchittanand.yoga.User
import com.sattchittanand.yoga.formatPhone
import com.sattchittanand.yoga.latinDigits
import com.sattchittanand.yoga.pickedOr
import java.util.Locale
import kotlin.math.roundToInt

private val CardSaver = Saver<OpenCard, String>(save = { it.saved() }, restore = { OpenCard.restore(it) })

@OptIn(ExperimentalMaterial3Api::class)
/** The teacher's day: the next day's classes, one per batch, each with its curriculum and its Meet link to share; each
 *  batch's everyday link and the group settings; the language and signing out. */
@Composable
fun TeacherTodayScreen(vm: AppViewModel, onLanguage: (String) -> Unit, openStudents: () -> Unit) {
    val home = vm.teacherHome ?: return Waiting(vm, vm::refresh)
    var card by rememberSaveable(stateSaver = CardSaver) { mutableStateOf(OpenCard()) }
    val cards = rememberSaveableStateHolder() // what is typed in a card is still there after its sequence was changed
    // A class's own list being changed, from which format; asked first when each student follows their own tag.
    var changing by rememberSaveable { mutableStateOf<Pair<Int, String>?>(null) }
    var starting by rememberSaveable { mutableStateOf<Int?>(null) }
    val change = { s: ClassSession ->
        val format = if (s.sequence != null) s.curriculum else s.ownCurriculum
        if (format != null) changing = s.id to format else starting = s.id
    }
    changing?.let { (id, format) ->
        (home.sessions + home.earlier).firstOrNull { it.id == id }?.let { s -> return SequenceEditor(vm, s, format) { changing = null } }
    }
    starting?.let { id -> vm.curricula?.let { StartFrom(it, { format -> changing = id to format; starting = null }) { starting = null } } }
    // No stretch at the page's ends: pulled down in quick succession it can stay stretched, and then takes the next tap.
    PullToRefreshBox(isRefreshing = vm.pulling, onRefresh = { vm.refresh(pulled = true) }, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState(), overscrollEffect = null).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Label(stringResource(R.string.brand_latin), Palette.saffron)
            Text(stringResource(R.string.classes_title), style = MaterialTheme.typography.headlineSmall)
            if (home.pendingStudents > 0) {
                SectionCard(Modifier.clickable(onClick = openStudents), tint = Palette.saffronLight) {
                    Text(pluralStringResource(R.plurals.students_waiting, home.pendingStudents, home.pendingStudents),
                        style = MaterialTheme.typography.titleMedium)
                }
            }
            home.sessions.forEach { s ->
                key(s.id) { // a class that appears above moves the cards, not what is in them
                    cards.SaveableStateProvider(s.id) {
                        SessionCard(vm, s, card.of(home.sessions) == s.id, home.batch(s.batch.key)?.meetLink, { change(s) }) { card = card.tapped(s.id, home.sessions) }
                    }
                }
            }
            if (home.earlier.isNotEmpty()) Earlier(vm, home.earlier, change)
            GroupCard(vm)
            Label(stringResource(R.string.language))
            LanguageChips(vm.prefs.lang, onLanguage)
            OutlinedButton(onClick = vm::logout, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.logout)) }
            Spacer(Modifier.height(8.dp))
        }
    }
}

/** One class: its curriculum, and its own link, to save and to share. Share hands the class's message to the share
 *  sheet, saving the link first if it was changed. */
@Composable
private fun SessionCard(vm: AppViewModel, s: ClassSession, open: Boolean, batchLink: String?, change: () -> Unit, toggle: () -> Unit) {
    val context = LocalContext.current
    // What the teacher has typed since the link was last saved; until then, and once saved, the server's link.
    var edit by rememberSaveable(s.id) { mutableStateOf<String?>(null) }
    val link = edit ?: if (s.ownLink) s.meetLink.orEmpty() else ""
    val changed = edit?.isNotBlank() == true
    val saved = stringResource(R.string.saved)
    val save = { share: ((String) -> Unit)? -> vm.saveLink(s.id, link.trim(), saved, { edit = null }, share) }
    // Tapped open below the open card, this one moves up as that one closes, so its day and time are brought back into view.
    val top = remember { BringIntoViewRequester() }
    val rows = with(LocalDensity.current) { Rect(0f, -12.dp.toPx(), 1f, 90.dp.toPx()) }
    var tapped by remember { mutableStateOf(false) }
    LaunchedEffect(open) {
        if (open && tapped) {
            withFrameNanos {} // once the cards are laid out
            top.bringIntoView(rows)
        }
        if (!open) tapped = false
    }
    SectionCard(Modifier.bringIntoViewRequester(top).clickable { tapped = true; toggle() }, tint = if (open) Palette.paper else Palette.cream) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${dayLabel(s.startsAt)} · ${timeLabel(s.startsAt)}", style = MaterialTheme.typography.labelLarge, color = Palette.muted)
                Text(s.batch.name, style = MaterialTheme.typography.titleLarge)
            }
            if (s.joined > 0) Pill(pluralStringResource(R.plurals.joined_count, s.joined, s.joined))
        }
        val status = when {
            s.ownLink -> s.meetLink!!
            batchLink != null -> stringResource(R.string.uses_standing_link)
            else -> stringResource(R.string.no_link_yet)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Dot(if (s.hasLink) Palette.moss else Palette.saffron)
            Text(status, style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        }
        if (open) {
            ClassTime(vm, s)
            Plan(vm, s, change)
            OutlinedTextField(
                link, { edit = it }, label = { Text(stringResource(R.string.meet_link)) },
                placeholder = { Text("meet.google.com/abc-defg-hij") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
            vm.error?.takeIf { it == "bad_meet_link" }?.let { Text(errorText(it), color = MaterialTheme.colorScheme.error) }
            // The link's save shows on the button tapped: Save, or Share, which saves a changed link first.
            var sharing by rememberSaveable(s.id) { mutableStateOf(false) }
            val linkSaving = vm.saving("link:${s.id}")
            val busyHere = linkSaving || vm.saving("share:${s.id}")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { if (!busyHere) { sharing = false; save(null) } }, enabled = changed, modifier = Modifier.weight(1f).height(52.dp)) {
                    SavingLabel(stringResource(R.string.save), linkSaving && !sharing)
                }
                Button(
                    onClick = {
                        if (busyHere) return@Button
                        sharing = true
                        if (changed) save { shareText(context, it) } else vm.shareSession(s.id) { shareText(context, it) }
                    },
                    enabled = changed || s.hasLink,
                    colors = ButtonDefaults.buttonColors(containerColor = Palette.saffron),
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, null)
                    Spacer(Modifier.width(8.dp))
                    SavingLabel(stringResource(R.string.share), busyHere && sharing, what = if (linkSaving) stringResource(R.string.saving) else null)
                }
            }
        }
    }
}

/** The class's length, a note when its time is the teacher's own, and Change time, which opens [ChangeTime]. */
@Composable
private fun ClassTime(vm: AppViewModel, s: ClassSession) {
    var changing by rememberSaveable(s.id) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.minutes, s.minutes) + if (s.timeSet) " · " + stringResource(R.string.time_set_by_you) else "",
            Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        TextButton(onClick = { changing = true }) { Text(stringResource(R.string.change_time)) }
    }
    if (changing) ChangeTime(vm, s) { changing = false }
}

/** Today's classes already over: each may be given a later time today, to try check-in and after class now, and its
 *  sequence put right to what was really done, while the students may still say how it went. */
@Composable
private fun Earlier(vm: AppViewModel, classes: List<ClassSession>, change: (ClassSession) -> Unit) {
    Label(stringResource(R.string.earlier_today))
    SectionCard {
        classes.forEachIndexed { i, s ->
            if (i > 0) HorizontalDivider(color = Palette.line)
            var changing by rememberSaveable(s.id) { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${s.batch.name} · ${timeLabel(s.startsAt)}", style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.minutes, s.minutes), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                }
                TextButton(onClick = { changing = true }) { Text(stringResource(R.string.change_time)) }
            }
            if (s.changeable) OwnSequence(vm, s) { change(s) }
            if (changing) ChangeTime(vm, s) { changing = false }
        }
    }
}

/** A class's own time: its start in India, on its own date, and its length, 10 minutes (after class opens as it starts)
 *  to 3 hours, typed in Latin or Devanagari digits. "In 5 minutes" fills in a start five minutes from now, to try
 *  check-in and after class at once. While Save is off, the sheet says why: a time that is no time, a length out of
 *  range, or a class that would be over already (6:30 typed at 15:00 for an evening class). A time the server refuses
 *  says why too, and the sheet stays open. */
@Composable
private fun ChangeTime(vm: AppViewModel, s: ClassSession, close: () -> Unit) {
    val india = s.startsAt.atZone(IST)
    var time by rememberSaveable(s.id) { mutableStateOf("%02d:%02d".format(Locale.US, india.hour, india.minute)) }
    var length by rememberSaveable(s.id) { mutableStateOf(s.minutes.toString()) }
    val typed = latinDigits(time).trim()
    val minutes = latinDigits(length).trim().toIntOrNull()
    val clock = Regex("^([01]?\\d|2[0-3]):([0-5]\\d)$").matchEntire(typed)
    val ends = clock?.let { india.toLocalDate().atTime(it.groupValues[1].toInt(), it.groupValues[2].toInt()).atZone(IST).toInstant() }
        ?.let { start -> minutes?.let { start.plusSeconds(it * 60L) } }
    val past = ends != null && !ends.isAfter(java.time.Instant.now())
    val lengthOk = minutes != null && minutes in Limits.CLASS_MINUTES
    val ok = clock != null && lengthOk && !past
    val why = when {
        time.isNotBlank() && clock == null -> R.string.err_bad_time
        length.isNotBlank() && !lengthOk -> R.string.class_length_help
        past -> R.string.err_class_past
        else -> null
    }
    val saving = vm.saving("time:${s.id}")
    val saved = stringResource(R.string.time_saved)
    LaunchedEffect(Unit) { vm.error = null }
    AlertDialog(
        onDismissRequest = { if (!saving) close() },
        title = { Text(stringResource(R.string.change_time)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${s.batch.name} · ${dayLabel(s.startsAt)}", style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                OutlinedTextField(time, { time = it; vm.error = null }, label = { Text(stringResource(R.string.class_starts)) },
                    placeholder = { Text("18:30") }, singleLine = true, isError = time.isNotBlank() && (clock == null || past),
                    modifier = Modifier.fillMaxWidth())
                AssistChip(onClick = {
                    val soon = java.time.Instant.now().plusSeconds(5 * 60).atZone(IST)
                    if (soon.toLocalDate() == india.toLocalDate()) time = "%02d:%02d".format(Locale.US, soon.hour, soon.minute)
                    vm.error = null
                }, label = { Text(stringResource(R.string.in_five_minutes)) })
                OutlinedTextField(length, { length = it.filter(Char::isDigit).take(3); vm.error = null }, label = { Text(stringResource(R.string.class_length)) },
                    singleLine = true, isError = length.isNotBlank() && !lengthOk, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Text(stringResource(R.string.class_length_help), style = MaterialTheme.typography.bodySmall, color = Palette.muted)
                // Why Save is off, or why the server refused the time.
                (why?.let { stringResource(it) } ?: vm.error?.let { errorText(it) })?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (ok && !saving && minutes != null) vm.setClassTime(s.id, typed, minutes, saved, close) }, enabled = ok) {
                SavingLabel(stringResource(R.string.save), saving)
            }
        },
        dismissButton = { TextButton(onClick = { if (!saving) close() }) { Text(stringResource(R.string.cancel)) } },
    )
}

/** The class's sequence, one tap to change. From a server that knows tags ([ClassSession.byTag]) the first choice is
 *  "Each student's tag": every student then sees and rates the sequence of their own tag, and the card says which one
 *  a student with no tag sees (the class's [ClassSession.curriculum], as the server gives it). Any other choice is one
 *  sequence for the whole class, shown under the choices, and may be changed for this class alone ([OwnSequence]); a
 *  class with a list of its own shows that one in place of the choices. */
@Composable
private fun Plan(vm: AppViewModel, s: ClassSession, change: () -> Unit) {
    val curricula = vm.curricula ?: return
    if (s.sequence != null) {
        Label(stringResource(R.string.class_sequence))
        OwnSequence(vm, s, change)
        HorizontalDivider(color = Palette.line)
        return
    }
    Label(stringResource(R.string.curriculum))
    val byTag = listOfNotNull(stringResource(R.string.each_students_tag).takeIf { s.byTag })
    val keys: List<String?> = byTag.map { null } + curricula.curricula.map { it.key }
    val chosen = if (s.byTag) s.ownCurriculum else s.curriculum
    val saving = keys.indexOfFirst { vm.saving("curriculum:${s.id}:${it.orEmpty()}") }.takeIf { it >= 0 }
    Choices(byTag + curricula.curricula.map { it.name }, keys.indexOf(chosen).takeIf { it >= 0 }, enabled = saving == null, perRow = 2, saving = saving) { i ->
        if (chosen != keys[i]) vm.setCurriculum(s.id, keys[i])
    }
    if (s.byTag && chosen == null) {
        Text(stringResource(R.string.by_tag_help, curricula.find(s.curriculum)?.name ?: curricula.curricula.firstOrNull()?.name.orEmpty()),
            style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
    } else curricula.find(chosen)?.let { plan ->
        Text(plan.about, style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        Sequence(plan, curricula, vm.prefs.lang, collapsed = 3)
    }
    if (s.changeable) OwnSequence(vm, s, change)
    HorizontalDivider(color = Palette.line)
}

/** Each batch's everyday Meet link, the class group's link (optional), and the group code with the invite. A link field
 *  shows the server's value, read again after each reload, unless the teacher is editing it. Save sends only the
 *  fields changed, each on its own: one the server refuses says why beside it, and the others are saved. */
@Composable
private fun GroupCard(vm: AppViewModel) {
    val home = vm.teacherHome ?: return
    val settings = home.settings
    val context = LocalContext.current
    val group = AppViewModel.GROUP_FIELD
    // What the teacher has typed, and what the server refused, by field: each batch's key, and the group's.
    var edits by rememberSaveable { mutableStateOf(mapOf<String, String>()) }
    var refused by rememberSaveable { mutableStateOf(mapOf<String, String>()) }
    var askNewCode by rememberSaveable { mutableStateOf(false) }
    val server = home.batches.associate { it.info.key to it.meetLink.orEmpty() } + (group to settings.groupLink.orEmpty())
    val shown = { field: String -> edits[field] ?: server[field].orEmpty() }
    val edit = { field: String, text: String ->
        edits = edits + (field to text)
        refused = refused - field
    }
    val changed = edits.filter { (field, text) -> text.trim() != server[field].orEmpty() }.mapValues { it.value.trim() }
    val saved = stringResource(R.string.saved)
    Label(stringResource(R.string.settings_title))
    SectionCard {
        Text(stringResource(R.string.standing_link), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(R.string.standing_link_help), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        home.batches.forEach { b ->
            val key = b.info.key
            // Named with when the batch meets, on this phone's clock.
            LinkField(shown(key), { edit(key, it) }, b.info.name + (batchTimeLines(b.info).firstOrNull()?.let { " · $it" } ?: ""),
                "meet.google.com/abc-defg-hij", refused[key])
        }
        LinkField(shown(group), { edit(group, it) }, stringResource(R.string.group_link), null, refused[group])
        val savingLinks = vm.saving("links")
        Button(
            onClick = {
                if (savingLinks) return@Button
                vm.saveLinks(changed[group], changed - group, saved) { ok, bad ->
                    edits = edits.filterKeys { it in changed && it !in ok }
                    refused = bad
                }
            },
            enabled = changed.isNotEmpty(),
        ) { SavingLabel(stringResource(R.string.save), savingLinks) }
        HorizontalDivider(color = Palette.line)
        Label(stringResource(R.string.group_code_label))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(settings.groupCode ?: "–", style = MaterialTheme.typography.displaySmall.copy(letterSpacing = 6.sp), color = Palette.moss,
                modifier = Modifier.weight(1f))
            val newCode = vm.saving("group-code")
            TextButton(onClick = { if (!newCode) askNewCode = true }) {
                Icon(Icons.Filled.Refresh, null)
                SavingLabel(stringResource(R.string.new_code), newCode)
            }
        }
        OutlinedButton(onClick = { vm.shareInvite { shareText(context, it) } }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.invite_students))
        }
    }
    if (askNewCode) {
        AlertDialog(
            onDismissRequest = { askNewCode = false },
            title = { Text(stringResource(R.string.new_code_ask)) },
            text = { Text(stringResource(R.string.new_code_why)) },
            confirmButton = { TextButton(onClick = { askNewCode = false; vm.newGroupCode() }) { Text(stringResource(R.string.new_code)) } },
            dismissButton = { TextButton(onClick = { askNewCode = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** A link to paste, with the reason the server [refused] it, if it did. */
@Composable
private fun LinkField(value: String, onChange: (String) -> Unit, label: String, placeholder: String?, refused: String?) {
    OutlinedTextField(
        value, onChange, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(), isError = refused != null,
        placeholder = if (placeholder == null) null else ({ Text(placeholder) }),
        supportingText = if (refused == null) null else ({ Text(errorText(refused)) }),
    )
}

@Composable
fun StudentsScreen(vm: AppViewModel) {
    LaunchedEffect(Unit) { vm.loadStudents() }
    // (name, new password). Saveable: the server has already changed the password, so it must survive rotation.
    var shownPassword by rememberSaveable { mutableStateOf<Pair<String, String>?>(null) }
    var askingPassword by rememberSaveable { mutableStateOf<Int?>(null) } // a new password signs the student out everywhere: ask first
    var askingRemove by rememberSaveable { mutableStateOf<Int?>(null) }
    var openStudent by rememberSaveable { mutableStateOf<Int?>(null) }
    var openItem by rememberSaveable { mutableStateOf<String?>(null) }
    vm.students.firstOrNull { it.user.id == openStudent }?.let { student ->
        val item = openItem
        if (item != null) {
            BackHandler { openItem = null }
            ItemHistoryScreen(vm, item, student) { openItem = null }
        } else {
            BackHandler { openStudent = null }
            StudentPractice(vm, student, back = { openStudent = null }) { openItem = it }
        }
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.students_title), style = MaterialTheme.typography.headlineSmall)
        if (vm.sharedNotes.isNotEmpty()) { // what students chose to share from their companion, one note at a time
            Label(stringResource(R.string.shared_title))
            Text(stringResource(R.string.shared_help), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
            vm.sharedNotes.forEach { n ->
                SectionCard(tint = Palette.cream) {
                    Text("“${n.text}”", style = MaterialTheme.typography.bodyLarge)
                    Text("${n.student} · ${dayLabel(n.sharedAt)}", style = MaterialTheme.typography.labelMedium, color = Palette.muted)
                }
            }
            Spacer(Modifier.height(4.dp))
            Label(stringResource(R.string.students_title))
        }
        if (vm.students.isEmpty()) {
            if (vm.busy || vm.error != null) Waiting(vm, { vm.loadStudents() }, Modifier.fillMaxWidth()) else Text(stringResource(R.string.no_students), color = Palette.muted)
        }
        vm.students.forEach { (student, joined, intake) ->
            key(student.id) { // the list is put in order again as students sign up and are placed: what is typed stays with its student
                var placing by rememberSaveable(student.id) { mutableStateOf(false) }
                val batch = vm.teacherHome?.batch(student.batch)
                // Waiting to be placed: one who has just signed up, or one approved before the batches went by day and time.
                val waiting = student.isWaiting
                SectionCard(tint = if (waiting) Palette.saffronLight else Palette.paper) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(student.name, style = MaterialTheme.typography.titleMedium)
                            Text("${formatPhone(student.phone)} · ${pluralStringResource(R.plurals.joined_count, joined, joined)}", style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                            if (batch != null && student.batchSince != null) {
                                Text(stringResource(R.string.batch_since, batch.info.name, dayLabel(student.batchSince)), style = MaterialTheme.typography.bodyMedium,
                                    color = Palette.moss)
                            }
                        }
                        Pill(
                            stringResource(
                                when {
                                    waiting || student.status == "pending" -> R.string.waiting
                                    student.status == "approved" -> R.string.approved
                                    else -> R.string.removed
                                },
                            ),
                        )
                    }
                    if (student.status != "rejected") TagRow(vm, student, intake?.suggestedTag)
                    IntakeSummary(vm, intake)
                    if (student.batch == null) {
                        Label(stringResource(R.string.place_in_batch))
                        // The batch the student asked for is chosen already: one tap confirms it, or another batch is picked.
                        val asked = vm.teacherHome?.batch(student.preferredBatch)
                        if (asked != null) Text(stringResource(R.string.asked_for, asked.info.name), style = MaterialTheme.typography.labelLarge, color = Palette.moss)
                        BatchPicker(vm, student, preselect = asked?.info?.key, action = if (student.status == "approved") R.string.place_in else R.string.approve_into)
                    } else if (placing) {
                        BatchPicker(vm, student, preselect = student.batch, action = R.string.move_to) { placing = false }
                    }
                    val status = vm.saving("status:${student.id}")
                    val password = vm.saving("password:${student.id}")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (student.status == "approved" && student.batch != null && !placing) {
                            OutlinedButton(onClick = { placing = true }) { Text(stringResource(R.string.move_batch)) }
                        }
                        if (student.status == "rejected" && student.batch != null) {
                            Button(onClick = { if (!status) vm.setStudentStatus(student.id, "approved") }) { SavingLabel(stringResource(R.string.take_back), status) }
                        }
                        if (student.status != "rejected") {
                            OutlinedButton(onClick = { if (!status) askingRemove = student.id }) { SavingLabel(stringResource(R.string.remove), status) }
                        }
                        TextButton(onClick = { if (!password) askingPassword = student.id }) { SavingLabel(stringResource(R.string.new_password), password) }
                    }
                    if (student.status == "approved") {
                        TextButton(onClick = { openStudent = student.id }) { Text(stringResource(R.string.each_item) + " ›") }
                    }
                }
            }
        }
    }
    vm.students.firstOrNull { it.user.id == askingPassword }?.let { student ->
        val name = student.user.name
        AlertDialog(
            onDismissRequest = { askingPassword = null },
            title = { Text(stringResource(R.string.new_password_ask, name)) },
            text = { Text(stringResource(R.string.new_password_why, name.substringBefore(' '))) },
            confirmButton = {
                TextButton(onClick = { askingPassword = null; vm.resetPassword(student.user.id) { shownPassword = name to it } },
                    enabled = !vm.saving("password:${student.user.id}")) {
                    Text(stringResource(R.string.new_password))
                }
            },
            dismissButton = { TextButton(onClick = { askingPassword = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    vm.students.firstOrNull { it.user.id == askingRemove }?.let { student ->
        val name = student.user.name
        AlertDialog(
            onDismissRequest = { askingRemove = null },
            title = { Text(stringResource(R.string.remove_ask, name)) },
            text = { Text(stringResource(R.string.remove_why, name.substringBefore(' '))) },
            confirmButton = {
                TextButton(onClick = { askingRemove = null; vm.setStudentStatus(student.user.id, "rejected") }) { Text(stringResource(R.string.remove)) }
            },
            dismissButton = { TextButton(onClick = { askingRemove = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    // The server has changed the password already: the dialog stays until OK, for the teacher to copy or share it.
    shownPassword?.let { (name, password) ->
        val context = LocalContext.current
        val message = stringResource(R.string.new_password_is, name, password)
        var copied by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            confirmButton = { TextButton(onClick = { shownPassword = null }) { Text(stringResource(R.string.ok)) } },
            dismissButton = {
                Row {
                    TextButton(onClick = { copyText(context, password); copied = true }) { Text(stringResource(if (copied) R.string.copied else R.string.copy)) }
                    TextButton(onClick = { shareText(context, message) }) { Text(stringResource(R.string.share)) }
                }
            },
            text = { Text(message, style = MaterialTheme.typography.titleMedium) },
        )
    }
}

/** A student's tag, the level the teacher notes for them: one of the studio's sequences, by its own name, or none. The
 *  teacher gives it and changes it at any time, whatever the student's batch, and the student sees it on their Me tab;
 *  it sets the sequence the student sees and rates. While a student has none, the tag their answers about themselves
 *  point to ([suggested], from the server) is named, for the teacher to give or not. */
@Composable
private fun TagRow(vm: AppViewModel, student: User, suggested: String?) {
    val curricula = vm.curricula ?: return // the tags' names are the studio's own
    var open by rememberSaveable(student.id) { mutableStateOf(false) }
    val saving = vm.saving("tag:${student.id}")
    val current = curricula.find(student.tag)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Label(stringResource(R.string.tag))
            if (current != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Pill(current.name, Palette.saffronLight, Palette.saffron)
                    student.tagSince?.let {
                        Text(stringResource(R.string.since, dayLabel(it, midSentence = true)), style = MaterialTheme.typography.labelMedium, color = Palette.muted)
                    }
                }
            } else {
                Text(stringResource(R.string.no_tag), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
            }
        }
        TextButton(onClick = { if (!saving) open = !open }) {
            SavingLabel(stringResource(if (current == null) R.string.give_tag else R.string.change_tag), saving)
        }
    }
    if (current == null) curricula.find(suggested)?.let {
        Text(stringResource(R.string.suggested_tag, it.name), style = MaterialTheme.typography.labelLarge, color = Palette.moss)
    }
    if (open) {
        val keys: List<String?> = curricula.curricula.map { it.key } + null
        Choices(curricula.curricula.map { it.name } + stringResource(R.string.no_tag), keys.indexOf(current?.key), perRow = 2) { i ->
            open = false
            if (keys[i] != student.tag) vm.setTag(student.id, keys[i])
        }
    }
}

/** A student's answers about themselves, for the teacher. Every answer is the student's to give or not, so only those
 *  given show: a line of age, height, weight and food, then pain, and the rest under "See all" (meals, the pain note,
 *  each self-assessment asana said something about). */
@Composable
private fun IntakeSummary(vm: AppViewModel, intake: Intake?) {
    if (intake == null) return NoAnswers()
    var all by rememberSaveable(intake) { mutableStateOf(false) }
    val facts = listOfNotNull(
        intake.age?.let { stringResource(R.string.intake_age, it) },
        intake.heightCm?.let { stringResource(R.string.intake_height, it) },
        intake.weightKg?.let { stringResource(R.string.intake_weight, it) },
        intake.food?.let { food -> FOODS.firstOrNull { it.first == food }?.let { stringResource(it.second) } ?: food },
    )
    val rated = intake.ratings.filter { it.said }
    val more = intake.meals != null || intake.painNote != null || rated.isNotEmpty()
    if (facts.isEmpty() && intake.pain.isEmpty() && !more) return NoAnswers()
    if (facts.isNotEmpty()) Text(facts.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
    if (intake.pain.isNotEmpty()) {
        val areas = intake.pain.map { area -> PAIN_AREAS.firstOrNull { it.first == area }?.let { stringResource(it.second) } ?: area }
        Text(stringResource(R.string.intake_pain, areas.joinToString(", ")), style = MaterialTheme.typography.bodyMedium, color = Palette.danger)
    }
    if (!more) return
    TextButton(onClick = { all = !all }) { Text(stringResource(if (all) R.string.show_less else R.string.see_all)) }
    if (all) {
        intake.meals?.let { Text(stringResource(R.string.intake_meals, it), style = MaterialTheme.typography.bodyMedium) }
        intake.painNote?.let { Text("“$it”", style = MaterialTheme.typography.bodyMedium) }
        rated.forEach { r ->
            val title = vm.curricula?.library?.get(r.item)?.title(vm.prefs.lang) ?: r.item
            val said = listOfNotNull(r.reaction?.let { stringResource(REACTIONS[it - 1]) }, stringResource(R.string.pain_flag).takeIf { r.pain })
            Text("$title: ${said.joinToString(" · ")}", style = MaterialTheme.typography.bodyMedium, color = if (r.pain) Palette.danger else Palette.ink)
        }
    }
}

@Composable
private fun NoAnswers() {
    Text(stringResource(R.string.intake_none), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
}

/** Choosing a student's batch, with a note for the review history: the batches one under another, each with when it
 *  meets, the note, and [action] ("Approve into …", "Place in …", "Move to …"), named with the batch chosen. [done]
 *  once it is saved: until then the picker and the note stay, so a move that fails can be sent again. */
@Composable
private fun BatchPicker(vm: AppViewModel, student: User, preselect: String?, action: Int, done: () -> Unit = {}) {
    val batches = vm.teacherHome?.batches ?: return
    var picked by rememberSaveable(student.id) { mutableStateOf<String?>(null) }
    val chosen = pickedOr(picked, batches.map { it.info.key }, preselect)
    var note by rememberSaveable(student.id) { mutableStateOf("") }
    BatchChoices(batches.map { it.info }, chosen) { picked = it }
    LimitedField(note, { note = it }, Limits.BATCH_NOTE, placeholder = { Text(stringResource(R.string.batch_note)) }, minLines = 2, maxLines = 3)
    val name = batches.firstOrNull { it.info.key == chosen }?.info?.name
    val saving = vm.saving("place:${student.id}")
    Button(onClick = { if (!saving) chosen?.let { vm.placeStudent(student.id, it, note, done) } }, enabled = name != null, modifier = Modifier.fillMaxWidth()) {
        SavingLabel(stringResource(action, name.orEmpty()), saving)
    }
}

/** One student's practice per item, for the teacher; each item opens its history and the box for feedback on it. */
@Composable
private fun StudentPractice(vm: AppViewModel, student: Student, back: () -> Unit, open: (String) -> Unit) {
    LaunchedEffect(student.user.id) { vm.loadItems(student.user.id) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BackHeader(student.user.name, back)
        Text("${formatPhone(student.user.phone)} · ${pluralStringResource(R.plurals.joined_count, student.joined, student.joined)}", color = Palette.muted)
        vm.curricula?.find(student.user.tag)?.let { tag -> // the level noted for them, whose sequence they see
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Label(stringResource(R.string.tag))
                Pill(tag.name, Palette.saffronLight, Palette.saffron)
            }
        }
        Label(stringResource(R.string.each_item))
        ItemList(vm, vm.items, teacherViewing = true, reload = { vm.loadItems(student.user.id) }, open = open)
    }
}

@Composable
fun InsightsScreen(vm: AppViewModel) {
    LaunchedEffect(Unit) { vm.loadInsights() }
    val data = vm.insights
    var reviewing by rememberSaveable { mutableStateOf<Int?>(null) }
    data?.sessions?.firstOrNull { it.id == reviewing }?.let { session ->
        BackHandler { reviewing = null }
        ClassReviewScreen(vm, session) { reviewing = null }
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(R.string.insights_title), style = MaterialTheme.typography.headlineSmall)
        if (data == null) {
            Waiting(vm, { vm.loadInsights() }, Modifier.fillMaxWidth())
            return@Column
        }
        StatTiles(
            Stat(data.approved.toString(), stringResource(R.string.students_title), Icons.Filled.Groups),
            Stat(data.moodChange?.let { String.format(Locale.US, "%+.1f", it) } ?: "–", stringResource(R.string.avg_lift), faces = "😐 → 🙂"),
            Stat(vm.sharedCount.toString(), stringResource(R.string.notes_shared), Icons.Filled.NoteAlt),
        )
        if (data.moodPairs > 0) Text(pluralStringResource(R.plurals.pairs, data.moodPairs, data.moodPairs), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)

        Label(stringResource(R.string.last_two_weeks))
        val withCheckins = data.sessions.filter { it.joined > 0 }
        if (withCheckins.isEmpty()) Text(stringResource(R.string.no_data), color = Palette.muted)
        withCheckins.forEach { s ->
            SectionCard(Modifier.clickable { reviewing = s.id }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.className, style = MaterialTheme.typography.titleMedium)
                        Text("${dayLabel(s.startsAt)} · ${timeLabel(s.startsAt)}", style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                    }
                    Pill(pluralStringResource(R.plurals.joined_count, s.joined, s.joined))
                }
                MoodRow(stringResource(R.string.before), s.moodBefore, Palette.moss)
                MoodRow(stringResource(R.string.after), s.moodAfter, Palette.saffron)
                Text(stringResource(R.string.review_open), style = MaterialTheme.typography.labelLarge, color = Palette.moss)
            }
        }

        if (data.feedback.isNotEmpty()) {
            Label(stringResource(R.string.what_students_said))
            data.feedback.forEach { f ->
                SectionCard(tint = Palette.cream) {
                    Text("“${f.text}”", style = MaterialTheme.typography.bodyLarge)
                    Text(f.name, style = MaterialTheme.typography.labelMedium, color = Palette.muted)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun MoodRow(label: String, mood: Double?, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FitText(label, Modifier.width(72.dp), MaterialTheme.typography.bodyMedium, Palette.muted)
        Bar(((mood ?: 0.0) / 5.0).toFloat(), color, Modifier.weight(1f))
        FitText(mood?.let { MOODS[(it.roundToInt() - 1).coerceIn(0, 4)] + String.format(Locale.US, " %.1f", it) } ?: "–", Modifier.width(64.dp))
    }
}
