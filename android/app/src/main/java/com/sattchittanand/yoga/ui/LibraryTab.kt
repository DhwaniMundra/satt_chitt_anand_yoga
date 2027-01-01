package com.sattchittanand.yoga.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SlowMotionVideo
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.LibraryEntry
import com.sattchittanand.yoga.LibraryItem
import com.sattchittanand.yoga.Limits
import com.sattchittanand.yoga.PoseArt
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.clips.ClipsViewModel
import com.sattchittanand.yoga.confirmItem
import com.sattchittanand.yoga.deleteItem
import com.sattchittanand.yoga.draft
import com.sattchittanand.yoga.entries
import com.sattchittanand.yoga.entriesFit
import com.sattchittanand.yoga.limitedTo
import com.sattchittanand.yoga.lists
import com.sattchittanand.yoga.loadLibrary
import com.sattchittanand.yoga.saveItem
import org.json.JSONArray
import org.json.JSONObject

/** The studio's library as tiles, each marked with what moves in it: the teacher's video or the animation. */
@Composable
fun LibraryTab(vm: AppViewModel, pages: Pages, clips: ClipsViewModel = viewModel()) {
    val curricula = vm.curricula ?: return Waiting(vm, vm::refresh)
    val context = LocalContext.current
    LaunchedEffect(Unit) { clips.refresh() }
    PoseLibrary(
        curricula.choices, vm.prefs.lang,
        head = { whole { TabHeader(stringResource(R.string.tab_library)) { NewButton(stringResource(R.string.new_pose)) { pages.open(What.NEW_POSE) } } } },
        hint = stringResource(R.string.search_poses, curricula.choices.size),
        key = {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(true to R.string.your_video, false to R.string.animation).forEach { (own, words) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Mark(own, null, 24.dp)
                        Text(stringResource(words), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                    }
                }
            }
        },
        mark = { item ->
            val own = item in clips.clips
            if (own || PoseArt.animation(context, item, null) != null) Mark(own, stringResource(if (own) R.string.your_video else R.string.animation), 28.dp, Modifier.offset(4.dp, (-4).dp))
        },
    ) { pages.open(What.POSE, key = it) }
}

/** What moves: the teacher's [own] video, or the app's animation. */
@Composable
private fun Mark(own: Boolean, words: String?, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).background(Palette.cream, CircleShape).padding(2.dp).background(if (own) Palette.rust else Palette.muted, CircleShape), contentAlignment = Alignment.Center) {
        Icon(if (own) Icons.Filled.Videocam else Icons.Filled.SlowMotionVideo, words, Modifier.size(15.dp), tint = Color.White)
    }
}

/** An item of the library, for the teacher: how it moves, with their own video to give in its place, and its body parts,
 *  benefits and cautions, each to change. Above those, whether students see them: a draft waits for Confirm, and from then
 *  on a change shows at once. */
@Composable
fun LibraryPage(vm: AppViewModel, key: String, pages: Pages, clips: ClipsViewModel = viewModel()) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var video by rememberSaveable { mutableStateOf(false) } // the page of a video on its way, left open
    LaunchedEffect(Unit) {
        if (vm.library == null) vm.loadLibrary()
        clips.refresh()
    }
    val entry = vm.library?.firstOrNull { it.item.key == key }
    val item = entry?.item ?: vm.curricula?.library?.get(key) ?: return LaunchedEffect(Unit) { pages.back() }
    val name = item.short(vm.prefs.lang).ifEmpty { item.name }
    if (clips.picked != null || video && clips.upload?.item == key) return VideoPage(vm, clips, item, name) { if (clips.picked != null) clips.unpick() else video = false }
    OpenedPage(name, pages::back, trailing = {
        if (entry != null) IconButton(onClick = { deleting = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete_pose), tint = Palette.danger) }
    }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(listOf(item.name, item.english, item.sanskrit).filter { it.isNotBlank() && it != name }.joinToString(" · "), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                color = Palette.muted)
            if (entry != null) EditButton(stringResource(R.string.edit_what, stringResource(R.string.pose_name))) { editing = "names" }
        }
        ClipCard(key, name, keep = false, vm = clips)
        GiveVideo(vm, clips, item) { video = true }
        clips.error?.let { Text(errorText(it), color = Palette.danger) }
        if (entry == null) return@OpenedPage Waiting(vm, vm::loadLibrary, Modifier.fillMaxWidth())
        val confirmed = stringResource(R.string.confirmed)
        Shown(vm, entry) { vm.confirmItem(key, confirmed) }
        EntriesCard(R.string.body_parts, item.bodyParts, { editing = "body_parts" }) { lines ->
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                lines.forEach { line ->
                    Surface(color = Palette.mossLight, contentColor = Palette.moss, shape = CircleShape) {
                        Text(line, Modifier.padding(horizontal = 14.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp))
                    }
                }
            }
        }
        EntriesCard(R.string.benefits, item.benefits, { editing = "benefits" }) { Lines(it, Icons.Filled.CheckCircle, Palette.moss) }
        EntriesCard(R.string.cautions, item.cautions, { editing = "cautions" }) { Lines(it, Icons.Filled.Warning, Palette.danger) }
    }
    if (entry == null) return
    when (val what = editing) {
        null -> Unit
        "names" -> NamesSheet(vm, item) { editing = null }
        else -> EntriesSheet(vm, entry, what) { editing = null }
    }
    val deleted = stringResource(R.string.pose_deleted)
    if (deleting) {
        Ask(stringResource(R.string.delete_ask, name), deletes(vm, entry, hasVideo = key in clips.clips), stringResource(R.string.delete), { deleting = false }, danger = true) {
            vm.deleteItem(key, deleted) { pages.back(); clips.refresh() }
        }
    }
}

/** What goes with an item, and what stays. */
@Composable
private fun deletes(vm: AppViewModel, entry: LibraryEntry, hasVideo: Boolean): String {
    val sequences = entry.usedIn.joinToString(", ") { vm.curricula?.find(it)?.name ?: it }
    return listOfNotNull(if (sequences.isEmpty()) stringResource(R.string.delete_pose_unused) else stringResource(R.string.delete_pose_from, sequences),
        stringResource(R.string.delete_pose_video).takeIf { hasVideo }, stringResource(R.string.delete_pose_keeps)).joinToString(" ")
}

/** Whether students see what is written about the item: a draft, with Confirm, or what they have in front of them. */
@Composable
private fun Shown(vm: AppViewModel, entry: LibraryEntry, confirm: () -> Unit) {
    val confirming = vm.saving("confirm")
    when {
        entry.draft -> Surface(Modifier.fillMaxWidth(), color = Palette.saffronLight, shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, Palette.line)) {
            FlowRow(Modifier.padding(start = 14.dp, top = 6.dp, end = 6.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.VisibilityOff, null, Modifier.size(20.dp), tint = Palette.rust)
                    Text(stringResource(R.string.draft_hidden), style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp))
                }
                Button(onClick = { if (!confirming) confirm() }, Modifier.heightIn(min = 48.dp)) { SavingLabel(stringResource(R.string.confirm), confirming) }
            }
        }
        entry.confirmed -> Hint(Icons.Filled.Visibility, stringResource(R.string.students_see))
    }
}

/** One of the item's lists, with its pencil. */
@Composable
private fun EntriesCard(title: Int, lines: List<String>, edit: () -> Unit, show: @Composable (List<String>) -> Unit) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PartTitle(stringResource(title), Modifier.weight(1f))
            EditButton(stringResource(R.string.edit_what, stringResource(title)), edit)
        }
        if (lines.isEmpty()) Text(stringResource(R.string.nothing_here), style = MaterialTheme.typography.bodyMedium, color = Palette.muted) else show(lines)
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

private val TITLES = mapOf("body_parts" to R.string.body_parts, "benefits" to R.string.benefits, "cautions" to R.string.cautions)

/** One of the item's lists ([which], the server's name for it) to change, an entry a line. It says when students will see
 *  the change: at once, or once the draft is confirmed. */
@Composable
private fun EntriesSheet(vm: AppViewModel, entry: LibraryEntry, which: String, close: () -> Unit) {
    val before = entry.item.lists.getValue(which)
    var text by rememberSaveable { mutableStateOf(before.joinToString("\n")) }
    val saving = vm.saving("item")
    val saved = stringResource(R.string.saved)
    val fits = entriesFit(text)
    LaunchedEffect(Unit) { vm.error = null }
    Sheet(stringResource(TITLES.getValue(which)), { if (!saving) close() }) {
        OutlinedTextField(text, { text = it; vm.error = null }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.one_a_line)) }, minLines = 4, isError = !fits,
            shape = MaterialTheme.shapes.small,
            supportingText = if (fits) null else ({ Text(stringResource(R.string.entries_limit, Limits.ENTRIES, Limits.ENTRY), color = Palette.danger) }))
        Hint(if (entry.confirmed) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, stringResource(if (entry.confirmed) R.string.seen_at_once else R.string.saved_as_draft))
        Hint(Icons.Filled.Info, stringResource(R.string.in_every_language))
        vm.error?.let { Text(errorText(it), color = Palette.danger) }
        WideButton(stringResource(R.string.save), { vm.saveItem(entry.item.key, JSONObject().put(which, JSONArray(entries(text))), saved) { close() } },
            enabled = fits && entries(text) != before, saving = saving)
    }
}

@Composable
private fun NameField(value: String, label: Int, onChange: (String) -> Unit) {
    OutlinedTextField(value, { onChange(it.limitedTo(Limits.NAME)) }, Modifier.fillMaxWidth(), label = { Text(stringResource(label)) }, singleLine = true, shape = MaterialTheme.shapes.small)
}

/** An item's names, to change. */
@Composable
private fun NamesSheet(vm: AppViewModel, item: LibraryItem, close: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(item.name) }
    var english by rememberSaveable { mutableStateOf(item.english) }
    var sanskrit by rememberSaveable { mutableStateOf(item.sanskrit) }
    val saving = vm.saving("item")
    val saved = stringResource(R.string.saved)
    val changes = JSONObject().apply {
        if (name.trim() != item.name) put("name", name.trim())
        if (english.trim() != item.english) put("english", english.trim())
        if (sanskrit.trim() != item.sanskrit) put("sanskrit", sanskrit.trim())
    }
    LaunchedEffect(Unit) { vm.error = null }
    Sheet(stringResource(R.string.pose_name), { if (!saving) close() }) {
        NameField(name, R.string.pose_name) { name = it }
        NameField(english, R.string.english_name) { english = it }
        NameField(sanskrit, R.string.sanskrit_name) { sanskrit = it }
        vm.error?.let { Text(errorText(it), color = Palette.danger) }
        WideButton(stringResource(R.string.save), { vm.saveItem(item.key, changes, saved) { close() } }, enabled = name.isNotBlank() && changes.length() > 0, saving = saving)
    }
}

/** A pose, breath or meditation of the teacher's own: its kind and names. Once it is added its page opens, for its video
 *  and its words. */
@Composable
fun NewPosePage(vm: AppViewModel, pages: Pages) {
    var type by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    var english by rememberSaveable { mutableStateOf("") }
    var sanskrit by rememberSaveable { mutableStateOf("") }
    val leave = leaving(name.isNotBlank() || english.isNotBlank() || sanskrit.isNotBlank(), pages::back)
    val added = stringResource(R.string.pose_added)
    LaunchedEffect(Unit) { if (vm.library == null) vm.loadLibrary() }
    OpenedPage(stringResource(R.string.new_pose), leave, foot = {
        WideButton(stringResource(R.string.add_to_library), {
            val item = JSONObject().put("type", ITEM_TYPES[type].first).put("name", name.trim()).put("english", english.trim()).put("sanskrit", sanskrit.trim())
            vm.saveItem(null, item, added) { key ->
                pages.back()
                pages.open(What.POSE, key = key)
            }
        }, enabled = name.isNotBlank(), saving = vm.saving("item"))
    }) {
        Segments(ITEM_TYPES.map { stringResource(it.second) }, type) { type = it }
        NameField(name, R.string.pose_name) { name = it }
        NameField(english, R.string.english_name) { english = it }
        NameField(sanskrit, R.string.sanskrit_name) { sanskrit = it }
    }
}
