package com.sattchittanand.yoga.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.Curricula
import com.sattchittanand.yoga.ChatLine
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.companion.Care
import com.sattchittanand.yoga.companion.Caution
import com.sattchittanand.yoga.companion.CompanionNotice
import com.sattchittanand.yoga.companion.GemmaOnPhone
import com.sattchittanand.yoga.companion.GemmaState
import com.sattchittanand.yoga.companion.Problem
import com.sattchittanand.yoga.companion.Quote
import com.sattchittanand.yoga.companion.Step
import com.sattchittanand.yoga.companion.Strain
import com.sattchittanand.yoga.companion.Waiting
import java.time.ZoneId
import java.util.Locale

/** What a reply says it did, for each of the companion's tools. */
private val TOOL_LABELS = mapOf(
    "get_my_practice" to R.string.tool_practice,
    "asana_progress" to R.string.tool_progress,
    "get_upcoming_classes" to R.string.tool_schedule,
    "search_studio_notes" to R.string.tool_notes,
    "save_my_note" to R.string.tool_saved,
    "get_my_notes" to R.string.tool_memory,
)

/** The practice companion, Sadhana: Gemma on this phone. Until it is there and started, who she is and where it stands;
 *  then the conversation, which also shows while she starts once there is one. */
@Composable
fun AskScreen(vm: AppViewModel) {
    val gemma by vm.gemma.state.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        vm.gemma.refresh()
        if (vm.user?.isApproved == true) vm.loadItems() // for the question about a pose of their own
    }
    LaunchedEffect(gemma) { if (gemma !is GemmaState.Downloading) CompanionNotice.clear(context) } // the student sees for themselves
    val starting = gemma is GemmaState.Checking || gemma == GemmaState.OnPhone || gemma == GemmaState.Loading
    if (gemma == GemmaState.Ready || starting && vm.chat.isNotEmpty()) Column(Modifier.fillMaxSize()) { Conversation(vm, ready = !starting) } else BeforeChat(vm.gemma, gemma)
}

// ---------- until she can answer ----------

/** Where the companion stands before there is a conversation: the offer to download her, the download, its check, the
 *  start, or what went wrong. */
@Composable
private fun BeforeChat(gemma: GemmaOnPhone, state: GemmaState) {
    val notices = rememberNotices(CompanionNotice::canShow)
    when (state) {
        GemmaState.NotDownloaded -> Portrait(stringResource(R.string.sadhana_hello), stringResource(R.string.sadhana_who)) {
            Button(onClick = { if (!notices.allowed) notices.ask(false); gemma.download() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Icon(Icons.Filled.FileDownload, null)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.sadhana_download))
            }
            Text(stringResource(R.string.sadhana_size), Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium, color = Palette.muted, textAlign = TextAlign.Center)
            SectionCard {
                Fact(Icons.Filled.Lock, stringResource(R.string.chat_stays))
                Fact(Icons.Filled.Info, stringResource(R.string.not_medical))
            }
        }
        is GemmaState.Downloading -> {
            val title = when (state.waiting) {
                Waiting.WIFI -> R.string.waiting_wifi
                Waiting.NETWORK -> R.string.waiting_network
                null -> R.string.sadhana_downloading
            }
            Portrait(stringResource(title), stringResource(R.string.download_so_far, gb(state.done, unit = false), gb(state.total)), state.done.toFloat() / state.total) {
                SectionCard(tint = Palette.mossLight) {
                    Fact(Icons.Filled.CheckCircle, stringResource(if (notices.allowed) R.string.download_continues_tell else R.string.download_continues))
                }
                if (!notices.allowed) LesserButton(stringResource(R.string.tell_when_ready)) { notices.ask(true) }
                if (state.waiting == Waiting.WIFI) LesserButton(stringResource(R.string.use_mobile_data), onClick = gemma::useMobileData)
                TextButton(onClick = gemma::cancel, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(R.string.cancel)) }
            }
        }
        is GemmaState.Checking -> Portrait(stringResource(R.string.download_checking), stringResource(R.string.sadhana_almost), state.done.toFloat() / state.total)
        GemmaState.OnPhone, GemmaState.Loading, GemmaState.Ready -> Portrait(stringResource(R.string.sadhana_starting), stringResource(R.string.sadhana_starting_help), NO_END)
        is GemmaState.TooLittleMemory -> Portrait(stringResource(R.string.sadhana_memory), stringResource(R.string.sadhana_memory_help, gb(state.totalBytes)), resting = true) {
            SectionCard { Fact(Icons.Filled.Info, stringResource(R.string.sadhana_cloud)) }
        }
        is GemmaState.Failed -> {
            val (title, help) = when (state.problem) {
                Problem.NO_SPACE -> R.string.no_space to R.string.no_space_help
                Problem.WRONG_FILE -> R.string.download_wrong to R.string.download_wrong_help
                Problem.DOWNLOAD -> R.string.download_stopped to R.string.download_stopped_help
                Problem.START -> R.string.sadhana_no_start to R.string.sadhana_no_start_help
            }
            Portrait(stringResource(title), stringResource(help), resting = true) {
                if (state.problem != Problem.START) {
                    Button(onClick = { gemma.download() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.try_again)) }
                }
            }
        }
    }
}

/** Her face, with her eyes closed when [resting]; her name or her words stand beside it. */
@Composable
private fun Sadhana(size: Dp, resting: Boolean = false) =
    Image(painterResource(if (resting) R.drawable.sadhana_resting else R.drawable.sadhana), null, Modifier.size(size).clip(CircleShape))

/** A ring that turns without saying how far it is. */
private const val NO_END = -1f

/** Sadhana in the middle of the page over a [title] and a [line], and [foot] at its foot. [progress]: how far something has
 *  come, as a ring round her, with her eyes closed meanwhile, as when [resting]. */
@Composable
private fun Portrait(title: String, line: String, progress: Float? = null, resting: Boolean = progress != null, foot: @Composable ColumnScope.() -> Unit = {}) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(20.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.ask_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
            Column(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.size(if (progress == null) 176.dp else 216.dp), contentAlignment = Alignment.Center) {
                    Sadhana(176.dp, resting)
                    if (progress == NO_END) CircularProgressIndicator(Modifier.fillMaxSize(), color = Palette.moss, trackColor = Palette.line, strokeWidth = 8.dp)
                    else if (progress != null) CircularProgressIndicator({ progress.coerceIn(0f, 1f) }, Modifier.fillMaxSize(), color = Palette.moss, trackColor = Palette.line, strokeWidth = 8.dp, gapSize = 0.dp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    Text(line, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = foot)
        }
    }
}

@Composable
private fun Fact(icon: ImageVector, words: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, Modifier.size(22.dp), tint = Palette.moss)
        Text(words, style = MaterialTheme.typography.bodyMedium)
    }
}

/** "2.6 GB", or without its [unit]. */
private fun gb(bytes: Long, unit: Boolean = true) = String.format(Locale.US, if (unit) "%.1f GB" else "%.1f", bytes / 1e9)

// ---------- the conversation ----------

/** The conversation, and the box to ask in, [ready] once she has started. */
@Composable
private fun ColumnScope.Conversation(vm: AppViewModel, ready: Boolean) {
    var question by rememberSaveable { mutableStateOf("") }
    var clearing by rememberSaveable { mutableStateOf(false) }
    val list = rememberLazyListState()
    val open = vm.user?.isApproved == true
    var scrolled by remember { mutableStateOf(false) }
    // The newest message at the top of the view: a long reply is read from its start. No animation on opening.
    LaunchedEffect(vm.chat.size, vm.asking) {
        if (vm.chat.isEmpty()) return@LaunchedEffect
        val newest = vm.chat.size - if (vm.asking) 0 else 1
        if (scrolled) list.animateScrollToItem(newest) else list.scrollToItem(newest)
        scrolled = true
    }
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 2.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Sadhana(52.dp)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.sadhana), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium.copy(fontSize = 19.sp))
            Text(stringResource(if (ready) R.string.sadhana_is else R.string.sadhana_starting), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        }
        if (vm.chat.isNotEmpty()) {
            IconButton(onClick = { clearing = true }, enabled = !vm.asking) { Icon(Icons.Filled.Delete, stringResource(R.string.chat_clear), tint = Palette.moss) }
        }
    }
    HorizontalDivider(color = Palette.line)
    if (vm.chat.isEmpty()) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)) {
            Sadhana(144.dp)
            Text(stringResource(R.string.sadhana_hello), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Text(stringResource(R.string.sadhana_who), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        }
    } else {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, PaddingValues(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(vm.chat) { line ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (line.fromStudent) Mine(line.text) else Hers(line)
                    line.care?.let { CareCard(it, line.cautions) }
                    (line.steps.map { it.item } + line.quotes.map { it.item }).distinct().forEach { item ->
                        ItemCard(item, vm.curricula?.library?.get(item)?.short(vm.prefs.lang), line.steps.filter { it.item == item }, line.pains[item] ?: 0,
                            line.quotes.filter { it.item == item })
                    }
                    if (line.strains.isNotEmpty()) StrainsCard(line.strains, vm.curricula)
                }
            }
            if (vm.asking) item { Thinking() }
        }
    }
    if (!open) { // next to the box it explains, whatever the conversation above
        Surface(color = Palette.mossLight, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            Text(stringResource(R.string.err_pending, LocalTeacher.current), Modifier.padding(12.dp), style = MaterialTheme.typography.bodyLarge)
        }
    } else if (!vm.asking && ready) {
        Suggestions(vm)
    }
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            question, { question = it }, placeholder = { Text(stringResource(R.string.ask_hint)) }, modifier = Modifier.weight(1f), enabled = open && ready, maxLines = 4,
            shape = RoundedCornerShape(28.dp), colors = fieldColors(),
        )
        FilledIconButton(onClick = { vm.ask(question); question = "" }, enabled = open && ready && question.isNotBlank() && !vm.asking, modifier = Modifier.size(52.dp)) {
            Icon(Icons.AutoMirrored.Filled.Send, stringResource(R.string.ask_send))
        }
    }
    Text(stringResource(R.string.ask_disclaimer, LocalTeacher.current), Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), color = Palette.muted, textAlign = TextAlign.Center)
    if (clearing) {
        AlertDialog(
            onDismissRequest = { clearing = false },
            title = { Text(stringResource(R.string.chat_clear_ask)) },
            text = { Text(stringResource(R.string.chat_clear_help)) },
            confirmButton = { TextButton(onClick = { clearing = false; vm.clearChat() }) { Text(stringResource(R.string.chat_clear), color = Palette.danger) } },
            dismissButton = { TextButton(onClick = { clearing = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Questions to ask with a tap, each in a few words: the student's own pose that most needs a look, the next class, a
 *  sore knee, the week. */
@Composable
private fun Suggestions(vm: AppViewModel) {
    val mine = vm.itemsOf()?.firstOrNull()?.let { vm.curricula?.library?.get(it.item)?.short(vm.prefs.lang) }
    val chips = listOfNotNull(
        Triple(Icons.Filled.Event, stringResource(R.string.sugg_class), stringResource(R.string.sugg_class_ask)),
        Triple(Icons.Filled.Healing, stringResource(R.string.sugg_knee), stringResource(R.string.sugg_knee_ask)),
        mine?.let { Triple(Icons.Filled.SelfImprovement, it, stringResource(R.string.sugg_asana, it)) },
        Triple(Icons.Filled.DateRange, stringResource(R.string.sugg_week), stringResource(R.string.sugg_week_ask)),
    )
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        chips.forEach { (icon, words, question) ->
            Surface({ vm.ask(question) }, shape = CircleShape, color = Palette.paper, border = BorderStroke(1.5.dp, Palette.moss.copy(alpha = 0.4f))) {
                Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Icon(icon, null, Modifier.size(20.dp), tint = Palette.moss)
                    Text(words, style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp), color = Palette.moss)
                }
            }
        }
    }
}

@Composable
private fun Mine(text: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(color = Palette.moss, shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp), modifier = Modifier.widthIn(max = 290.dp)) {
            Text(text, Modifier.padding(horizontal = 15.dp, vertical = 11.dp), color = Color.White, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** What stands beside her small face: a reply, or that she is thinking. */
@Composable
private fun Hers(border: BorderStroke, content: @Composable ColumnScope.() -> Unit) {
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Sadhana(36.dp)
        Surface(color = Palette.paper, border = border, shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp), modifier = Modifier.weight(1f, fill = false)) {
            Column(Modifier.padding(horizontal = 15.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
        }
    }
}

/** A reply, and under it, small, what she looked at for it. */
@Composable
private fun Hers(line: ChatLine) = Hers(if (line.urgent) BorderStroke(2.dp, Palette.danger) else BorderStroke(1.dp, Palette.line)) {
    if (line.urgent) Text(stringResource(R.string.urgent_label), color = Palette.danger, style = MaterialTheme.typography.titleMedium)
    Text(simpleMarkdown(line.text), style = MaterialTheme.typography.bodyLarge)
    val looked = line.tools.mapNotNull { TOOL_LABELS[it] }.map { stringResource(it) }
    if (looked.isNotEmpty()) Text(looked.joinToString(" · "), style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), color = Palette.muted)
}

@Composable
private fun Thinking() = Hers(BorderStroke(1.dp, Palette.line)) {
    Row(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CircularProgressIndicator(Modifier.size(18.dp), color = Palette.moss, strokeWidth = 2.dp)
        Text(stringResource(R.string.ask_thinking_phone), color = Palette.muted)
    }
}

/** An item a reply looked up: how it went the last few times, how many times in all it has had strain or pain ([pains]), and
 *  what was written about it, each as typed, whatever the language, in the order it was written: the student's note on
 *  their latest strain or pain, and the teacher's words. The app's own card, under Gemma's reply, read out as one. [name]
 *  is the item's, once the library is here. */
@Composable
private fun ItemCard(item: String, name: String?, steps: List<Step>, pains: Int, quotes: List<Quote>) = DataCard {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PosePicture(item, Modifier.size(48.dp))
        if (name != null) Text(name, style = MaterialTheme.typography.titleMedium)
    }
    if (steps.isNotEmpty()) {
        Row {
            steps.forEach { step ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Plant(step.reaction, description = stringResource(REACTIONS[(step.reaction - 1).coerceIn(0, 3)]))
                    FitText(dateFormat("d MMM").format(step.at.atZone(ZoneId.systemDefault())), style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), color = Palette.muted)
                }
            }
        }
    }
    if (pains > 0) Text(pluralStringResource(R.plurals.pain_times, pains, pains), style = MaterialTheme.typography.bodyMedium, color = Palette.danger)
    if (steps.isNotEmpty() && quotes.isNotEmpty()) HorizontalDivider(color = Palette.line)
    quotes.forEach { quote ->
        Column {
            val wrote = if (quote.fromStudent) stringResource(R.string.you_wrote) else stringResource(R.string.teacher_wrote, LocalTeacher.current)
            Text("$wrote · ${dayLabel(quote.at)}", style = MaterialTheme.typography.labelMedium, color = if (quote.fromStudent) Palette.muted else Palette.moss)
            Text("“${quote.text}”", style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** What to take care of: who should not do the poses asked about, in the notes' own words ([cautions]), then the app's fixed
 *  lines on the health topic the reply is about. Never in Gemma's words. */
@Composable
private fun CareCard(care: Care, cautions: List<Caution>) = DataCard {
    Text(stringResource(R.string.care_title), style = MaterialTheme.typography.labelMedium, color = Palette.danger)
    cautions.forEach { (pose, text) ->
        Text(buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("$pose: ") }; append(text) }, style = MaterialTheme.typography.bodyLarge)
    }
    stringArrayResource(care.lines).forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
}

/** Every strain or pain in the days a reply looked at: "Setu Bandhasana (5 times), Vajrasana". */
@Composable
private fun StrainsCard(strains: List<Strain>, curricula: Curricula?) = DataCard {
    Column {
        Text(stringResource(R.string.strains_title), style = MaterialTheme.typography.labelMedium, color = Palette.danger)
        PoseNames("", strains.map { it.asana to if (it.times == 1) it.asana else stringResource(R.string.strain_times, it.asana, it.times) }, curricula,
            style = MaterialTheme.typography.bodyLarge)
    }
}

/** A card of the app's own under a reply, not from Gemma; a screen reader reads it as one. */
@Composable
private fun DataCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(color = Palette.paper, border = BorderStroke(1.dp, Palette.line), shape = MaterialTheme.shapes.medium,
        modifier = Modifier.padding(start = 44.dp).fillMaxWidth().semantics(mergeDescendants = true) {}) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

/** Gemma writes light Markdown: "**bold**", "* " or "- " bullets, and a bullet's long text wrapped onto indented
 *  lines. Shown as bold text and "•", with the wrapped lines joined up again. */
private fun simpleMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    val bullet = Regex("^\\s*[*-]\\s+")
    val lines = mutableListOf<String>()
    for (raw in text.lines()) {
        val wrapped = raw.isNotBlank() && raw[0].isWhitespace() && !bullet.containsMatchIn(raw) && lines.lastOrNull().orEmpty().isNotBlank()
        if (wrapped) lines[lines.lastIndex] += " " + raw.trim() else lines += raw.replace(bullet, "• ")
    }
    lines.forEachIndexed { i, line ->
        if (i > 0) append("\n")
        line.split("**").forEachIndexed { j, part ->
            if (j % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(part) } else append(part)
        }
    }
}
