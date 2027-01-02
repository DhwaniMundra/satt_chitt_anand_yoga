package com.sattchittanand.yoga.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.Limits
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.SessionInsight
import com.sattchittanand.yoga.Student
import com.sattchittanand.yoga.formatPhone
import com.sattchittanand.yoga.limitedTo
import java.time.Instant
import java.time.ZoneId

/** What the teacher can open over a tab. */
enum class What { CLASS, SEQUENCE, REVIEW, STRAINS, CLASSES, NOTES, FEEDBACK, SETTINGS, PASSWORD, BATCH, NEW_BATCH, STUDENT, POSES_WENT, POSE_WENT, POSE, NEW_POSE }

/** A page opened over a tab: [what], of which class or student ([id]) or which batch, pose or sequence ([key]). [n] tells it
 *  from the same page opened another time. */
data class Opened(val what: What, val id: Int, val key: String, val n: Int)

/** The pages opened one over another on the teacher's tabs, the last on top. */
class Pages(opened: List<Opened> = emptyList()) {
    var all by mutableStateOf(opened); private set
    val top get() = all.lastOrNull()
    private val closed = mutableListOf<Int>()
    private var last = opened.maxOfOrNull { it.n } ?: 0

    fun open(what: What, id: Int = 0, key: String = "") {
        all = all + Opened(what, id, key, ++last)
    }

    fun back() {
        closed += (top ?: return).n
        all = all.dropLast(1)
    }

    /** Calls [forget] with each page closed since the last time. */
    fun closed(forget: (Int) -> Unit) {
        closed.forEach(forget)
        closed.clear()
    }

    companion object {
        val Saver = Saver<Pages, List<String>>(
            save = { pages -> pages.all.map { "${it.what} ${it.id} ${it.n} ${it.key}" } },
            restore = { Pages(it.map { page -> page.split(' ', limit = 4).let { (what, id, n, key) -> Opened(What.valueOf(what), id.toInt(), key, n.toInt()) } }) },
        )
    }
}

/** [tab], or the [page] opened last over it. What is under a page keeps its place and what was typed in it until it shows
 *  again; the phone's Back closes the page on top. */
@Composable
fun OverTab(pages: Pages, page: @Composable (Opened) -> Unit, tab: @Composable () -> Unit) {
    val kept = rememberSaveableStateHolder()
    BackHandler(pages.top != null, pages::back)
    val top = pages.top
    key(top?.n) { kept.SaveableStateProvider(top?.n ?: 0) { if (top == null) tab() else page(top) } }
    LaunchedEffect(pages.all) { pages.closed(kept::removeState) }
}

/** The page the teacher opened. */
@Composable
fun TeacherPage(vm: AppViewModel, pages: Pages, page: Opened, onLanguage: (String) -> Unit) {
    val back = pages::back
    when (page.what) {
        What.CLASS -> ClassPage(vm, page.id, pages)
        What.SEQUENCE -> vm.teacherHome?.classes?.firstOrNull { it.id == page.id }.orBack(back) { SequenceEditor(vm, it, page.key, back) }
        What.REVIEW -> reviewed(vm, page.id).orBack(back) { ClassReviewScreen(vm, it, back) }
        What.STRAINS -> StrainsPage(vm, pages)
        What.CLASSES -> ClassesWentPage(vm, pages)
        What.NOTES -> SharedNotesPage(vm, pages)
        What.FEEDBACK -> FeedbackPage(vm, back)
        What.SETTINGS -> SettingsPage(vm, pages, onLanguage)
        What.PASSWORD -> ChangePassword(vm, back)
        What.BATCH -> vm.teacherHome?.batch(page.key).orBack(back) { BatchPage(vm, it, pages) }
        What.NEW_BATCH -> BatchPage(vm, null, pages)
        What.STUDENT -> StudentPage(vm, page.id, pages)
        What.POSES_WENT -> vm.students.firstOrNull { it.user.id == page.id }.orBack(back) { PosesWentPage(vm, it, pages) }
        What.POSE_WENT -> vm.students.firstOrNull { it.user.id == page.id }.orBack(back) { ItemHistoryScreen(vm, page.key, it, back) }
        What.POSE -> LibraryPage(vm, page.key, pages)
        What.NEW_POSE -> NewPosePage(vm, pages)
    }
}

/** [show] what the page is about, or the page before once that is there no longer. */
@Composable
fun <T : Any> T?.orBack(back: () -> Unit, show: @Composable (T) -> Unit) {
    if (this != null) show(this) else LaunchedEffect(Unit) { back() }
}

/** A class to say how it went: one of the last two weeks, or of today. */
private fun reviewed(vm: AppViewModel, id: Int): SessionInsight? = vm.insights?.sessions?.firstOrNull { it.id == id }
    ?: vm.teacherHome?.classes?.firstOrNull { it.id == id }?.let { SessionInsight(it.id, it.startsAt, it.batch.name, it.joined, null, null) }

// ---------- what the teacher's screens share ----------

/** A page: its [title] with an arrow back, its [content], and [foot], which stays in sight below it. */
@Composable
fun OpenedPage(title: String, back: () -> Unit, trailing: @Composable () -> Unit = {}, foot: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            BackHeader(title, back, trailing)
            content()
        }
        if (foot != null) Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = foot)
    }
}

/** A tab's title, with what it offers at the end of the line; one with words in it ([wide]) goes under the title where a
 *  large font leaves it no room. */
@Composable
fun TabHeader(title: String, line: String = "", wide: Boolean = false, trailing: @Composable () -> Unit) {
    val words = @Composable { modifier: Modifier ->
        Column(modifier) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        }
    }
    if (wide && largeFont()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { words(Modifier); trailing() }
    else Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        words(Modifier.weight(1f))
        trailing()
    }
}

/** A round button at the end of a tab's title. */
@Composable
fun RoundButton(icon: ImageVector, words: String, onClick: () -> Unit) {
    Surface(onClick, shape = CircleShape, color = Palette.mossLight, modifier = Modifier.size(48.dp)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, words, tint = Palette.moss) }
    }
}

/** A wide button, the page's or the sheet's one thing to do. */
@Composable
fun WideButton(words: String, onClick: () -> Unit, enabled: Boolean = true, saving: Boolean = false, icon: ImageVector? = null, color: Color = Palette.moss) {
    Button(onClick = { if (!saving) onClick() }, enabled = enabled, colors = ButtonDefaults.buttonColors(containerColor = color),
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        if (icon != null) {
            Icon(icon, null)
            Spacer(Modifier.width(10.dp))
        }
        SavingLabel(words, saving)
    }
}

/** A wide button without a ground, for what is not the page's first thing to do. */
@Composable
fun WideTextButton(words: String, onClick: () -> Unit, saving: Boolean = false, icon: ImageVector? = null, color: Color = Palette.moss) {
    TextButton(onClick = { if (!saving) onClick() }, colors = ButtonDefaults.textButtonColors(contentColor = color), modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
        }
        SavingLabel(words, saving)
    }
}

/** A name to type: a long one takes the lines it needs, and has none of its own. */
@Composable
fun NameField(name: String, label: Int, onChange: (String) -> Unit) {
    OutlinedTextField(name, { onChange(it.replace("\n", "").limitedTo(Limits.NAME)) }, Modifier.fillMaxWidth(), label = { Text(stringResource(label)) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), shape = MaterialTheme.shapes.small, colors = fieldColors())
}

/** The pencil beside what can be changed; [words] says what, for a screen reader. */
@Composable
fun EditButton(words: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    IconButton(onClick, modifier) { Icon(Icons.Filled.Edit, words, Modifier.size(22.dp), tint = Palette.moss) }
}

/** For a button in a line of words: it stays as tall as a finger needs, and the line takes 12 dp less above and below it. */
fun Modifier.slim() = layout { measurable, constraints ->
    val placed = measurable.measure(constraints)
    val cut = 12.dp.roundToPx()
    layout(placed.width, (placed.height - 2 * cut).coerceAtLeast(0)) { placed.place(0, -cut) }
}

/** A heading over a part of a page. */
@Composable
fun PartTitle(words: String, modifier: Modifier = Modifier) {
    Text(words, modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
}

/** A card of one line or two that opens something. */
@Composable
fun TapCard(onClick: () -> Unit, tint: Color = Palette.paper, content: @Composable RowScope.() -> Unit) {
    Surface(onClick, Modifier.fillMaxWidth(), color = tint, shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, Palette.line)) {
        Row(Modifier.padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

/** A small fact with its icon before it, in a muted line. */
@Composable
fun Hint(icon: ImageVector, words: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, Modifier.padding(top = 1.dp).size(20.dp), tint = Palette.muted)
        Text(words, style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
    }
}

/** Leaves with [close], asking first when something [changed] is not saved; the phone's Back does the same. */
@Composable
fun leaving(changed: Boolean, close: () -> Unit): () -> Unit {
    var asking by rememberSaveable { mutableStateOf(false) }
    val leave = { if (changed) asking = true else close() }
    BackHandler(onBack = leave)
    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.leave_unsaved)) },
            confirmButton = { TextButton(onClick = { asking = false; close() }) { Text(stringResource(R.string.leave)) } },
            dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(R.string.keep_changing)) } },
        )
    }
    return leave
}

/** Asks before something that cannot simply be taken back: [why] says what will happen. */
@Composable
fun Ask(title: String, why: String, action: String, close: () -> Unit, danger: Boolean = false, go: () -> Unit) {
    AlertDialog(
        onDismissRequest = close,
        title = { Text(title) },
        text = { Text(why) },
        confirmButton = {
            TextButton(onClick = { close(); go() }, colors = ButtonDefaults.textButtonColors(contentColor = if (danger) Palette.danger else Palette.moss)) { Text(action) }
        },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.cancel)) } },
    )
}

// ---------- students in a line ----------

/** The first few students' faces, one partly over the next. */
@Composable
fun Faces(vm: AppViewModel, students: List<Student>, size: Dp = 34.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
        students.take(4).forEach { s -> ProfilePhoto(vm.photos.of(s.user), size, Modifier.border(2.dp, Palette.paper, CircleShape)) }
    }
}

/** A sheet of students, each leading to their profile; those in [ticked] have checked in. */
@Composable
fun StudentsSheet(vm: AppViewModel, title: String, students: List<Student>, close: () -> Unit, ticked: Collection<Int> = emptyList(), open: (Int) -> Unit) {
    val checkedIn = stringResource(R.string.has_checked_in)
    Sheet(title, close) {
        Column {
            students.forEach { s ->
                Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { open(s.user.id) }.heightIn(min = 56.dp).padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProfilePhoto(vm.photos.of(s.user), 44.dp)
                    Column(Modifier.weight(1f)) {
                        Text(s.user.name, style = MaterialTheme.typography.bodyLarge)
                        Text(formatPhone(s.user.phone), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                    }
                    if (s.user.id in ticked) Icon(Icons.Filled.CheckCircle, checkedIn, tint = Palette.moss)
                    Chevron()
                }
            }
        }
    }
}

/** A day without its weekday, for a date beside other words: "18 Jan". */
@Composable
fun shortDay(at: Instant): String = dateFormat("d MMM").format(at.atZone(ZoneId.systemDefault()))

/** "8 students". */
@Composable
fun studentsCount(n: Int) = pluralStringResource(R.plurals.students_count, n, n)
