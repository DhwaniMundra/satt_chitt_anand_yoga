package com.sattchittanand.yoga.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.Intake
import com.sattchittanand.yoga.ItemSummary
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.Student
import com.sattchittanand.yoga.User
import com.sattchittanand.yoga.deactivated
import com.sattchittanand.yoga.formatPhone
import kotlin.math.roundToInt

/** A student's profile: who they are, the batch and the tag the teacher gives them, what they told about themselves and
 *  shared, and how each pose has gone. At its foot, a new password and Deactivate, or Activate; each asks first. */
@Composable
fun StudentPage(vm: AppViewModel, id: Int, pages: Pages) {
    val s = vm.students.firstOrNull { it.user.id == id }
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    var read by rememberSaveable { mutableStateOf(false) } // [AppViewModel.items] are this student's
    LaunchedEffect(s == null) {
        if (s == null) vm.loadStudents()
        else if (!read || vm.items.isEmpty()) {
            vm.loadItems(id)
            read = true
        }
    }
    val context = LocalContext.current
    OpenedPage(stringResource(R.string.student), pages::back, trailing = {
        if (s != null) IconButton(onClick = { dial(context, s.user.phone) }) { Icon(Icons.Filled.Phone, stringResource(R.string.call_student, s.user.name), tint = Palette.moss) }
    }) {
        if (s == null) return@OpenedPage Waiting(vm, vm::loadStudents, Modifier.fillMaxWidth())
        Who(vm, s)
        if (!s.deactivated) BatchAndTag(vm, s, { sheet = "place" }) { sheet = "tag" }
        AboutStudent(vm, s.user, s.intake)
        vm.sharedNotes.filter { it.studentId == id }.forEach { n ->
            SectionCard(tint = Palette.mossLight) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Filled.NoteAlt, null, tint = Palette.moss)
                    Column(Modifier.weight(1f)) {
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.health_note_shared), style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp))
                            Text(shortDay(n.sharedAt), style = MaterialTheme.typography.labelMedium, color = Palette.muted)
                        }
                        Text("“${n.text}”", style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
        PosesWent(vm, s, if (read) vm.items else emptyList(), pages)
        Access(vm, s) { sheet = "place" }
    }
    if (s != null) when (sheet) {
        "place" -> PlaceSheet(vm, s) { sheet = null }
        "tag" -> TagSheet(vm, s.user) { sheet = null }
    }
}

/** Opens the phone's dialler on a student's number. */
private fun dial(context: Context, phone: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)))
    } catch (_: ActivityNotFoundException) {
    }
}

@Composable
private fun Who(vm: AppViewModel, s: Student) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        ProfilePhoto(vm.photos.of(s.user), 88.dp)
        Column(Modifier.weight(1f)) {
            Text(s.user.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            Text(formatPhone(s.user.phone), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
            Text(pluralStringResource(R.plurals.month_classes, s.joined, s.joined), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
            if (s.deactivated) s.user.statusSince?.let {
                Text(stringResource(R.string.deactivated_since, shortDay(it)), style = MaterialTheme.typography.bodyMedium, color = Palette.danger)
            }
        }
    }
}

/** The batch and the tag, each with its pencil. Without a tag, the one the student's answers point to is offered. */
@Composable
private fun BatchAndTag(vm: AppViewModel, s: Student, place: () -> Unit, tag: () -> Unit) {
    val curricula = vm.curricula
    val batch = vm.teacherHome?.batch(s.user.batch)?.info?.name
    val asked = vm.teacherHome?.batch(s.user.preferredBatch)?.info?.name
    val current = curricula?.find(s.user.tag)
    val suggested = curricula?.find(s.intake?.suggestedTag).takeIf { current == null }
    SectionCard(tint = if (s.user.isWaiting) Palette.saffronLight else Palette.paper) {
        Given(stringResource(R.string.batch), stringResource(if (batch == null) R.string.place_student else R.string.move_student, s.user.name), place) {
            Text(batch ?: if (asked == null) stringResource(R.string.asked_for_none) else stringResource(R.string.asked_for, asked), style = MaterialTheme.typography.titleMedium)
        }
        HorizontalDivider(color = Palette.line)
        Given(stringResource(R.string.tag), stringResource(R.string.edit_what, stringResource(R.string.tag)), tag) {
            if (current != null) Tag(current.name) else Text(stringResource(R.string.no_tag), style = MaterialTheme.typography.bodyLarge, color = Palette.muted)
        }
        if (suggested != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.suggested_why), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = { if (!vm.saving("tag:${s.user.id}")) vm.setTag(s.user.id, suggested.key) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    SavingLabel(stringResource(R.string.give_suggested, suggested.name), vm.saving("tag:${s.user.id}"))
                }
            }
        }
    }
}

@Composable
private fun Given(what: String, edit: String, change: () -> Unit, value: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(what, Modifier.widthIn(min = 52.dp), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        Row(Modifier.weight(1f)) { value() }
        EditButton(edit, change)
    }
}

/** The tag: one of the studio's sequences, by its own name, or none. */
@Composable
private fun TagSheet(vm: AppViewModel, user: User, close: () -> Unit) {
    val curricula = vm.curricula?.curricula.orEmpty()
    LaunchedEffect(Unit) { vm.error = null }
    Sheet(stringResource(R.string.tag), close) {
        Text(stringResource(R.string.tag_sets), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val pick = { key: String? -> close(); if (key != user.tag) vm.setTag(user.id, key) }
            curricula.forEach { c -> Option(c.name, "", user.tag == c.key) { pick(c.key) } }
            Option(stringResource(R.string.no_tag), "", curricula.none { it.key == user.tag }) { pick(null) }
        }
    }
}

// ---------- what they told ----------

private val PAINS = mapOf("knee" to R.string.knee_pain, "back" to R.string.back_pain, "neck" to R.string.neck_pain, "shoulder" to R.string.shoulder_pain,
    "hip" to R.string.hip_pain, "other" to R.string.other_pain)

/** What the student told about themselves, each answer theirs to give or not: only those given show. Meals and how the
 *  first poses felt come with See all. */
@Composable
private fun AboutStudent(vm: AppViewModel, user: User, intake: Intake?) {
    var all by rememberSaveable { mutableStateOf(false) }
    SectionCard {
        PartTitle(stringResource(R.string.about_student, user.name.substringBefore(' ')))
        val facts = listOfNotNull(
            intake?.age?.let { Icons.Filled.Cake to stringResource(R.string.intake_age, it) },
            intake?.heightCm?.let { Icons.Filled.Straighten to stringResource(R.string.intake_height, it) },
            intake?.weightKg?.let { Icons.Filled.MonitorWeight to stringResource(R.string.intake_weight, it) },
            intake?.food?.let { food -> Icons.Filled.Restaurant to (FOODS.firstOrNull { it.first == food }?.let { stringResource(it.second) } ?: food) },
        )
        val rated = intake?.ratings.orEmpty().filter { it.said }
        val more = intake?.meals != null || rated.isNotEmpty()
        if (facts.isNotEmpty()) Facts(facts)
        intake?.pain.orEmpty().takeIf { it.isNotEmpty() }?.let { areas ->
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                areas.forEach { area ->
                    Surface(color = Palette.dangerLight, contentColor = Palette.dangerDeep, shape = CircleShape) {
                        Row(Modifier.padding(horizontal = 11.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Filled.Healing, null, Modifier.size(17.dp))
                            Text(PAINS[area]?.let { stringResource(it) } ?: area, style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp))
                        }
                    }
                }
            }
        }
        intake?.painNote?.let { Text("“$it”", style = MaterialTheme.typography.bodyMedium) }
        if (facts.isEmpty() && intake?.pain.isNullOrEmpty() && intake?.painNote == null && !more) Text(stringResource(R.string.intake_none), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        if (!more) return@SectionCard
        if (all) {
            intake?.meals?.let { Text(stringResource(R.string.intake_meals, it), style = MaterialTheme.typography.bodyMedium) }
            rated.forEach { r ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PosePicture(r.item, Modifier.size(40.dp))
                    Text(vm.curricula?.library?.get(r.item)?.short(vm.prefs.lang) ?: r.item, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Text(listOfNotNull(r.reaction?.let { stringResource(REACTIONS[it - 1]) }, stringResource(R.string.mark_strain).takeIf { r.pain }).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium, color = if (r.pain) Palette.danger else Palette.muted)
                }
            }
        }
        TextButton(onClick = { all = !all }) { Text(stringResource(if (all) R.string.show_less else R.string.see_all)) }
    }
}

/** Facts side by side, each under its icon; two to a row with a large font. */
@Composable
private fun Facts(facts: List<Pair<ImageVector, String>>) {
    val inRow = if (largeFont()) 2 else 4
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        facts.chunked(inRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                row.forEach { (icon, words) ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(icon, null, tint = Palette.moss)
                        WholeWords(words, Modifier.fillMaxWidth(), MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp), textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

// ---------- how each pose went ----------

/** The first three poses the student has practised, those with strain or pain before the others, and the way to all. Each
 *  opens its history, where the teacher writes to the student about it. */
@Composable
private fun PosesWent(vm: AppViewModel, s: Student, items: List<ItemSummary>, pages: Pages) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PartTitle(stringResource(R.string.how_poses_went), Modifier.weight(1f))
            if (items.size > 3) {
                TextButton(onClick = { pages.open(What.POSES_WENT, s.user.id) }) {
                    Text(stringResource(R.string.all), style = MaterialTheme.typography.labelLarge)
                    Chevron()
                }
            }
        }
        if (items.isEmpty()) {
            if (vm.busy || vm.error != null) Waiting(vm, { vm.loadItems(s.user.id) }, Modifier.fillMaxWidth())
            else Text(stringResource(R.string.no_items_teacher), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        }
        PoseTiles(vm, items.take(3)) { pages.open(What.POSE_WENT, s.user.id, it) }
    }
}

/** Every pose a student has practised. */
@Composable
fun PosesWentPage(vm: AppViewModel, id: Int, pages: Pages) {
    LaunchedEffect(id) { if (vm.items.isEmpty()) vm.loadItems(id) }
    OpenedPage(stringResource(R.string.how_poses_went), pages::back) {
        vm.students.firstOrNull { it.user.id == id }?.let { Text(it.user.name, style = MaterialTheme.typography.bodyMedium, color = Palette.muted) }
        if (vm.items.isEmpty()) Waiting(vm, { vm.loadItems(id) }, Modifier.fillMaxWidth())
        PoseTiles(vm, vm.items) { pages.open(What.POSE_WENT, id, it) }
    }
}

@Composable
private fun PoseTiles(vm: AppViewModel, items: List<ItemSummary>, open: (String) -> Unit) {
    val inRow = tilesInARow()
    items.chunked(inRow).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { PoseWent(vm, it, Modifier.weight(1f)) { open(it.item) } }
            repeat(inRow - row.size) { Column(Modifier.weight(1f)) { } }
        }
    }
}

/** A pose as it has gone lately: its picture, the plant of the answers, and its word or, in red, how often it hurt. */
@Composable
private fun PoseWent(vm: AppViewModel, item: ItemSummary, modifier: Modifier, open: () -> Unit) {
    val lately = item.trend?.recent?.roundToInt()?.coerceIn(1, 4)
    val small = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp)
    Column(modifier.clickable(role = Role.Button, onClick = open).padding(bottom = 4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PosePicture(item.item, Modifier.width(84.dp))
        WholeWords(vm.curricula?.library?.get(item.item)?.short(vm.prefs.lang) ?: item.item, Modifier.fillMaxWidth(), small, textAlign = TextAlign.Center)
        if (lately != null) Plant(lately, size = 26.dp)
        val words = if (item.painTimes > 0) pluralStringResource(R.plurals.pain_count, item.painTimes, item.painTimes) else lately?.let { stringResource(REACTIONS[it - 1]) }
        words?.let { WholeWords(it, Modifier.fillMaxWidth(), small, if (item.painTimes > 0) Palette.danger else Palette.muted, TextAlign.Center) }
    }
}

// ---------- their access ----------

/** A new password, and Deactivate or Activate. */
@Composable
private fun Access(vm: AppViewModel, s: Student, place: () -> Unit) {
    val context = LocalContext.current
    val id = s.user.id
    val first = s.user.name.substringBefore(' ')
    var asking by rememberSaveable { mutableStateOf<String?>(null) }
    // The server has changed the password already: it stays on screen until OK, through a rotation too.
    var password by rememberSaveable { mutableStateOf<String?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (s.deactivated) {
            // Back into their batch or, if that was deleted meanwhile, into one chosen now.
            WideButton(stringResource(R.string.activate), { if (vm.teacherHome?.batch(s.user.batch) != null) vm.setStudentStatus(id, "approved") else place() },
                saving = vm.saving("status:$id"), icon = Icons.Filled.PersonAdd)
            return@Column
        }
        OutlinedButton(onClick = { if (!vm.saving("password:$id")) asking = "password" }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
            Icon(Icons.Filled.Key, null, Modifier.padding(end = 10.dp).size(22.dp))
            SavingLabel(stringResource(R.string.give_password), vm.saving("password:$id"))
        }
        WideTextButton(stringResource(R.string.deactivate_student), { asking = "deactivate" }, saving = vm.saving("status:$id"), icon = Icons.Filled.PersonOff, color = Palette.danger)
    }
    when (asking) {
        "password" -> Ask(stringResource(R.string.new_password_ask, s.user.name), stringResource(R.string.new_password_why, first), stringResource(R.string.new_password), { asking = null }) {
            vm.resetPassword(id) { password = it }
        }
        "deactivate" -> Ask(stringResource(R.string.deactivate_ask, s.user.name), stringResource(R.string.deactivate_why, first), stringResource(R.string.deactivate), { asking = null },
            danger = true) { vm.setStudentStatus(id, "rejected") }
    }
    password?.let { new ->
        val message = stringResource(R.string.new_password_is, s.user.name, new)
        var copied by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = {},
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            confirmButton = { TextButton(onClick = { password = null }) { Text(stringResource(R.string.ok)) } },
            dismissButton = {
                Row {
                    TextButton(onClick = { copyText(context, new); copied = true }) { Text(stringResource(if (copied) R.string.copied else R.string.copy)) }
                    TextButton(onClick = { shareText(context, message) }) { Text(stringResource(R.string.share)) }
                }
            },
            text = { Text(message, style = MaterialTheme.typography.titleMedium) },
        )
    }
}
