package com.sattchittanand.yoga.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbsUpDown
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.ClassSession
import com.sattchittanand.yoga.Curricula
import com.sattchittanand.yoga.Curriculum
import com.sattchittanand.yoga.Limits
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.Student
import com.sattchittanand.yoga.faces
import com.sattchittanand.yoga.followed
import com.sattchittanand.yoga.members
import com.sattchittanand.yoga.planOf
import java.time.Instant
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.delay

/** A class, opened: its time and its link, each to change; the sequence it follows; who has checked in; and its message to
 *  share, which stays in sight. One that is over keeps its time, to hold it again later today, and its sequence, to put
 *  right to what was done, and says how it went. */
@Composable
fun ClassPage(vm: AppViewModel, id: Int, pages: Pages) {
    val now = rememberNow()
    val context = LocalContext.current
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    val close = { sheet = null }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(Unit) {
        if (vm.students.isEmpty() && !vm.busy) vm.loadStudents()
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { // only while the app is in front
            while (true) { // the check-ins as they are now, and as they come, from an hour before the class
                val at = Instant.now()
                if (vm.teacherHome?.classes?.any { it.id == id && at >= it.startsAt.minusSeconds(3600) && at < it.endsAt } == true) vm.refreshDay()
                delay(60_000)
            }
        }
    }
    vm.teacherHome?.classes?.firstOrNull { it.id == id }.orBack(pages::back) { s ->
        val over = s.endsAt <= now
        val members = s.members(vm.students)
        OpenedPage(s.batch.name, pages::back, trailing = { ClassChip(s, now) }, foot = if (over) null else ({
            WideButton(stringResource(R.string.share_with_class), { if (s.hasLink) vm.shareSession(s.id) { shareText(context, it) } else sheet = "link" },
                saving = vm.saving("share:${s.id}"), icon = Icons.Filled.Share, color = Palette.saffron)
        })) {
            ListCard(
                {
                    val length = stringResource(R.string.minutes, s.minutes) + if (s.timeSet) " · " + stringResource(R.string.time_set_by_you) else ""
                    Fact(Icons.Filled.Schedule, "${dayLabel(s.startsAt)} · ${timeLabel(s.startsAt)}", length, stringResource(R.string.change_time)) { sheet = "time" }
                },
                if (over) null else ({
                    val link = if (s.ownLink) s.meetLink.orEmpty().removePrefix("https://") else if (s.hasLink) stringResource(R.string.everyday_link, s.batch.name) else stringResource(R.string.no_link_yet)
                    Fact(Icons.Filled.Videocam, stringResource(R.string.meet), link, stringResource(R.string.change_link)) { sheet = "link" }
                }),
                if (over) ({ ListRow(Icons.Filled.ThumbsUpDown, stringResource(R.string.review_title)) { pages.open(What.REVIEW, s.id) } }) else null,
            )
            SequenceCard(vm, s, members, over) { format -> pages.open(What.SEQUENCE, s.id, format) }
            CheckedIn(vm, s, members, over) { sheet = "students" }
        }
        when (sheet) {
            "time" -> ClassTimeSheet(vm, s, close)
            "link" -> ClassLinkSheet(vm, s, close)
            "students" -> StudentsSheet(vm, checkedInTitle(s, members, over), members, close, s.joinedIds) { pages.open(What.STUDENT, it) }
        }
    }
}

/** A fact with its icon, and a pencil to change it. */
@Composable
private fun Fact(icon: ImageVector, fact: String, line: String, edit: String, change: () -> Unit) {
    Row(Modifier.padding(start = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, tint = Palette.moss)
        Column(Modifier.weight(1f)) {
            Text(fact, style = MaterialTheme.typography.titleMedium)
            Text(line, style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        }
        EditButton(edit, onClick = change)
    }
}

@Composable
private fun checkedInTitle(s: ClassSession, members: List<Student>, over: Boolean) = when {
    members.isEmpty() -> pluralStringResource(if (over) R.plurals.joined_count else R.plurals.checked_in_count, s.joined, s.joined)
    else -> stringResource(if (over) R.string.joined_of else R.string.checked_in_of, s.joined, members.size)
}

/** Who has checked in, out of the class: the first faces, those checked in with a tick; a tap opens everyone. */
@Composable
private fun CheckedIn(vm: AppViewModel, s: ClassSession, members: List<Student>, over: Boolean, open: () -> Unit) {
    SectionCard(if (members.isEmpty()) Modifier else Modifier.clickable(role = Role.Button, onClick = open)) {
        PartTitle(checkedInTitle(s, members, over))
        if (members.isEmpty()) {
            if (vm.students.isNotEmpty()) Text(stringResource(R.string.no_students_in_batch), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
            return@SectionCard
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            members.take(4).forEach { m ->
                Box {
                    val name = m.user.name.substringBefore(' ')
                    ProfilePhoto(vm.photos.of(m.user), 46.dp, description = if (m.user.id in s.joinedIds) "$name: ${stringResource(R.string.has_checked_in)}" else name)
                    if (m.user.id in s.joinedIds) {
                        Box(Modifier.align(Alignment.BottomEnd).offset(5.dp, 4.dp).size(22.dp).background(Palette.paper, CircleShape).padding(2.dp)
                            .background(Palette.moss, CircleShape), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Check, null, Modifier.size(14.dp), tint = Color.White) }
                    }
                }
            }
            if (members.size > 4) Text("+%d".format(locale(), members.size - 4), style = MaterialTheme.typography.titleMedium, color = Palette.muted)
        }
    }
}

// ---------- the sequence ----------

/** What the class follows: the sequence of each student's own tag, one for everyone, or a list of its own. The first two
 *  are to choose from until the class is [over]. [change] opens the class's own list, from the sequence it starts from (a
 *  key of the curricula). */
@Composable
private fun SequenceCard(vm: AppViewModel, s: ClassSession, members: List<Student>, over: Boolean, change: (String) -> Unit) {
    val curricula = vm.curricula ?: return
    var oneForAll by rememberSaveable(s.id) { mutableStateOf(false) }
    var startFrom by rememberSaveable(s.id) { mutableStateOf(false) }
    var whole by rememberSaveable(s.id) { mutableStateOf<String?>(null) } // the sequence shown in full: a key, or "" for the class's own
    val saving = (listOf("") + curricula.curricula.map { it.key }).firstOrNull { vm.saving("curriculum:${s.id}:$it") }
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PartTitle(stringResource(R.string.class_follows), Modifier.weight(1f))
            if (saving != null) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            if (s.changeable) {
                TextButton(onClick = { (if (s.sequence != null) s.curriculum else s.ownCurriculum)?.let(change) ?: run { startFrom = true } }, Modifier.slim().heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Edit, null, Modifier.size(20.dp))
                    Text(stringResource(R.string.change), Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        if (s.sequence != null) {
            OwnList(vm, s, curricula) { whole = "" }
            return@SectionCard
        }
        val forAll = if (saving != null) saving.isNotEmpty() else oneForAll || s.ownCurriculum != null
        if (!over) Segments(listOf(stringResource(R.string.by_tag), stringResource(R.string.one_for_all)), if (forAll) 1 else 0) { i ->
            oneForAll = i == 1
            if (i == 0 && s.ownCurriculum != null && saving == null) vm.setCurriculum(s.id, null)
        }
        if (forAll) {
            val keys = curricula.curricula.map { it.key }
            if (!over) Choices(curricula.curricula.map { it.name }, keys.indexOf(saving ?: s.ownCurriculum).takeIf { it >= 0 }, enabled = saving == null, perRow = 2) { i ->
                if (keys[i] != s.ownCurriculum) vm.setCurriculum(s.id, keys[i])
            }
            curricula.find(s.ownCurriculum)?.let { PlanLine(it, curricula, pluralStringResource(R.plurals.steps, it.items.size, it.items.size)) { whole = it.key } }
        } else {
            curricula.followed(s, members).forEach { line -> PlanLine(line.plan, curricula, studentsCount(line.students), line.tag) { whole = line.plan.key } }
        }
    }
    if (startFrom) StartFrom(curricula, { startFrom = false; change(it) }) { startFrom = false }
    whole?.let { key -> (if (key.isEmpty()) curricula.planOf(s) else curricula.find(key))?.let { WholeSequence(vm, it, curricula, s.curriculum.takeIf { key.isEmpty() } ?: key) { whole = null } } }
}

/** A sequence in a line: its name ([tag] false: for those with no tag), [line] and three of its poses; a tap shows it whole. */
@Composable
private fun PlanLine(plan: Curriculum, curricula: Curricula, line: String, tag: Boolean = true, open: () -> Unit) {
    val words = @Composable { modifier: Modifier ->
        Column(modifier) {
            Text(if (tag) plan.name else stringResource(R.string.no_tag_sees, plan.name), style = MaterialTheme.typography.labelLarge)
            Text(line, style = MaterialTheme.typography.labelMedium, color = Palette.muted)
        }
    }
    val poses = @Composable { Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { curricula.faces(plan, 3).forEach { PosePicture(it, Modifier.size(44.dp), plan.key) } } }
    val row = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = open).heightIn(min = 48.dp)
    if (largeFont()) Column(row, verticalArrangement = Arrangement.spacedBy(6.dp)) { words(Modifier); poses() }
    else Row(row, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { words(Modifier.weight(1f)); poses() }
}

/** The class's own list, from the sequence it came from, and the way back to what the class followed before. */
@Composable
private fun OwnList(vm: AppViewModel, s: ClassSession, curricula: Curricula, open: () -> Unit) {
    var goingBack by rememberSaveable(s.id) { mutableStateOf(false) }
    val plan = curricula.planOf(s) ?: return
    Text(stringResource(R.string.sequence_from, plan.name), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
    Row(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = open), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        curricula.faces(plan, 5).forEach { PosePicture(it, Modifier.weight(1f, fill = false).width(52.dp), s.curriculum) }
        Chevron()
    }
    WideTextButton(stringResource(R.string.back_to_format), { goingBack = true }, saving = vm.saving("curriculum:${s.id}:${s.ownCurriculum.orEmpty()}"))
    if (goingBack) {
        Ask(curricula.find(s.ownCurriculum)?.let { stringResource(R.string.back_to_format_ask, it.name) } ?: stringResource(R.string.back_to_tags_ask), stringResource(R.string.back_to_format_why),
            stringResource(R.string.back_to_format), { goingBack = false }) { vm.setCurriculum(s.id, s.ownCurriculum) }
    }
}

/** A sequence from its first step to its last, in pictures. [key]: the curriculum whose pictures it takes. */
@Composable
private fun WholeSequence(vm: AppViewModel, plan: Curriculum, curricula: Curricula, key: String, close: () -> Unit) {
    Sheet(plan.name, close) {
        Column {
            plan.items.forEachIndexed { i, step ->
                if (i > 0) HorizontalDivider(color = Palette.line)
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PosePicture(step.item, Modifier.size(44.dp), key)
                    Text(curricula.library[step.item]?.short(vm.prefs.lang) ?: step.item, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(doseLabel(step), style = MaterialTheme.typography.labelLarge, color = Palette.moss)
                }
            }
        }
    }
}

// ---------- the time and the link ----------

/** A class's own time: its start in India, on its own date, and its length, 10 minutes (after class opens as it starts) to
 *  3 hours. "In 5 minutes" sets a start five minutes from now, to try check-in and after class at once. Save stays off for a
 *  class that would be over already; a time the server refuses says why, and the sheet stays. */
@Composable
private fun ClassTimeSheet(vm: AppViewModel, s: ClassSession, close: () -> Unit) {
    val india = s.startsAt.atZone(IST)
    var time by rememberSaveable { mutableStateOf(india.toLocalTime().truncatedTo(ChronoUnit.MINUTES).toString()) }
    var minutes by rememberSaveable { mutableStateOf(s.minutes) }
    val past = india.toLocalDate().atTime(LocalTime.parse(time)).atZone(IST).toInstant().plusSeconds(minutes * 60L) <= Instant.now()
    val saving = vm.saving("time:${s.id}")
    val saved = stringResource(R.string.time_saved)
    LaunchedEffect(Unit) { vm.error = null }
    Sheet(stringResource(R.string.change_time), { if (!saving) close() }) {
        TimeAndLength(time, { time = it; vm.error = null }, minutes) { minutes = it; vm.error = null }
        AssistChip(onClick = {
            val soon = Instant.now().plusSeconds(5 * 60).atZone(IST)
            if (soon.toLocalDate() == india.toLocalDate()) time = soon.toLocalTime().truncatedTo(ChronoUnit.MINUTES).toString()
            vm.error = null
        }, label = { Text(stringResource(R.string.in_five_minutes)) })
        (if (past) stringResource(R.string.err_class_past) else vm.error?.let { errorText(it) })?.let { Text(it, color = Palette.danger) }
        WideButton(stringResource(R.string.save), { vm.setClassTime(s.id, time, minutes, saved, close) }, enabled = !past, saving = saving)
    }
}

/** A class's own link, which comes before its batch's everyday one: to save, or to save and share at once. */
@Composable
private fun ClassLinkSheet(vm: AppViewModel, s: ClassSession, close: () -> Unit) {
    val context = LocalContext.current
    var link by rememberSaveable { mutableStateOf(if (s.ownLink) s.meetLink.orEmpty().removePrefix("https://") else "") }
    var sharing by rememberSaveable { mutableStateOf(false) }
    val saving = vm.saving("link:${s.id}")
    val saved = stringResource(R.string.saved)
    LaunchedEffect(Unit) { vm.error = null }
    Sheet(stringResource(R.string.meet_link), close) {
        Text(stringResource(R.string.link_only_here), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        LinkField(link, { link = it; vm.error = null }, stringResource(R.string.meet_link), MEET_EXAMPLE, vm.error)
        WideButton(stringResource(R.string.save_and_share), { sharing = true; vm.saveLink(s.id, link.trim(), saved, close) { shareText(context, it) } },
            enabled = link.isNotBlank(), saving = saving && sharing, icon = Icons.Filled.Share, color = Palette.saffron)
        WideTextButton(stringResource(R.string.save), { if (link.isNotBlank() && !saving) { sharing = false; vm.saveLink(s.id, link.trim(), saved, close, null) } },
            saving = saving && !sharing)
    }
}

const val MEET_EXAMPLE = "meet.google.com/abc-defg-hij"

/** A link to paste, on the lines it needs, with the reason the server refused it, if it did ([error], a code). */
@Composable
fun LinkField(link: String, onChange: (String) -> Unit, label: String, example: String?, error: String?) {
    OutlinedTextField(
        link, { onChange(it.replace("\n", "")) }, Modifier.fillMaxWidth(), label = { Text(label) }, isError = error != null, shape = MaterialTheme.shapes.small, colors = fieldColors(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done), placeholder = if (example == null) null else ({ Text(example) }),
        supportingText = if (error == null) null else ({ Text(errorText(error), color = Palette.danger) }),
    )
}

/** When a class starts, in India ("18:30"; null while none is chosen), and how long it is, side by side. */
@Composable
fun TimeAndLength(time: String?, onTime: (String) -> Unit, minutes: Int, onMinutes: (Int) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val start = @Composable { modifier: Modifier ->
        val shown = time?.let { dateFormat("h:mm a").format(LocalTime.parse(it)) } ?: stringResource(R.string.choose_time)
        PickField(stringResource(R.string.starts_india), shown, Icons.Filled.Schedule, modifier) { choosing = true }
    }
    if (largeFont()) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { start(Modifier.fillMaxWidth()); LengthField(minutes, Modifier.fillMaxWidth(), onMinutes) }
    else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { start(Modifier.weight(1f)); LengthField(minutes, Modifier.width(126.dp), onMinutes) }
    if (choosing) ChooseTime(time, { choosing = false }) { onTime(it); choosing = false }
}

/** What has been chosen, in a frame like a text field's; a tap chooses again. */
@Composable
private fun PickField(label: String, value: String, icon: ImageVector, modifier: Modifier, choose: () -> Unit) {
    Surface(choose, modifier, color = Palette.paper, shape = MaterialTheme.shapes.small, border = BorderStroke(1.dp, Palette.edge)) {
        Row(Modifier.heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 6.dp).semantics(mergeDescendants = true) { }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = Palette.muted)
                Text(value, style = MaterialTheme.typography.bodyLarge)
            }
            Icon(icon, null, Modifier.size(22.dp), tint = Palette.muted)
        }
    }
}

private val LENGTHS = listOf(10, 20, 30, 40, 45, 50, 55, 60, 75, 90, 105, 120, 150, 180).filter { it in Limits.CLASS_MINUTES }

@Composable
private fun LengthField(minutes: Int, modifier: Modifier, pick: (Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        PickField(stringResource(R.string.length), stringResource(R.string.minutes, minutes), Icons.Filled.ExpandMore, Modifier.fillMaxWidth()) { open = true }
        DropdownMenu(open, { open = false }, containerColor = Palette.paper) {
            (LENGTHS + minutes).distinct().sorted().forEach { n ->
                DropdownMenuItem({ Text(stringResource(R.string.minutes, n), color = if (n == minutes) Palette.moss else Palette.ink) }, { open = false; pick(n) })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChooseTime(time: String?, close: () -> Unit, pick: (String) -> Unit) {
    val at = time?.let(LocalTime::parse) ?: LocalTime.of(7, 0)
    val state = rememberTimePickerState(at.hour, at.minute, is24Hour = false)
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.starts_india)) },
        text = { TimeInput(state) },
        confirmButton = { TextButton(onClick = { pick(LocalTime.of(state.hour, state.minute).toString()) }) { Text(stringResource(R.string.ok)) } },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.cancel)) } },
    )
}
