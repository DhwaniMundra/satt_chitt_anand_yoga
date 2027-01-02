package com.sattchittanand.yoga.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.ClassSession
import com.sattchittanand.yoga.Home
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.RecentClass
import com.sattchittanand.yoga.User
import com.sattchittanand.yoga.planOf
import com.sattchittanand.yoga.toAsk
import com.sattchittanand.yoga.toTell
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay

/** The clock, ticking every 30 seconds, for countdowns. */
@Composable
fun rememberNow(): Instant {
    var now by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = Instant.now()
        }
    }
    return now
}

/** The student's day: how the last class went, the next class, its sequence, the week ahead, the classes of the week before,
 *  and the class group, calendar and reminder. While the next class is within the hour or under way, the tab is read again every two minutes, so a link
 *  the teacher has just shared appears; coming back to the app reads it again too ([AppViewModel.onResume]). What this
 *  phone has yet to send goes every two minutes while the app is open ([Main]). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(vm: AppViewModel, openMe: () -> Unit) {
    val home = vm.home ?: return Waiting(vm, vm::refresh)
    val now = rememberNow()
    var sayOf by rememberSaveable { mutableStateOf<Int?>(null) } // the class whose form is open
    var earlier by rememberSaveable { mutableStateOf(false) }
    var aboutMe by rememberSaveable { mutableStateOf(false) }
    var sequence by rememberSaveable { mutableStateOf(false) }
    val next = home.sessions.firstOrNull()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(next?.id) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { // only while the app is in front
            while (true) {
                delay(2 * 60_000)
                val at = Instant.now()
                if (next != null && at >= next.startsAt.minusSeconds(60 * 60) && at < next.endsAt) vm.refreshHome()
            }
        }
    }
    if (aboutMe) return IntakeScreen(vm) { aboutMe = false }
    home.recent.firstOrNull { it.id == sayOf }?.let { c ->
        BackHandler { sayOf = null }
        return AfterClassScreen(vm, c) { sayOf = null }
    }
    if (earlier) return EarlierClassesPage(vm, home.recent, say = { sayOf = it.id }) { earlier = false }
    if (sequence && next != null) return SequencePage(vm, next, sequenceTitle(next)) { sequence = false }
    if (home.batch != null) AskOnceForReminders(vm)
    CalendarChoice(vm)
    // No stretch at the page's ends: pulled down in quick succession it can stay stretched, and then takes the next tap.
    PullToRefreshBox(isRefreshing = vm.pulling, onRefresh = { vm.refresh(pulled = true) }, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState(), overscrollEffect = null).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val user = vm.user ?: home.user
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.greeting, user.name.substringBefore(' ')), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = openMe) { ProfilePhoto(vm.photos.of(user), 44.dp, description = stringResource(R.string.tab_me)) }
            }
            val asked = home.toAsk(now, vm.classesAside)
            if (asked != null) RecentClassCard(vm, asked, home.later) { sayOf = asked.id }
            if (user.isWaiting) WaitingCard(vm) { aboutMe = true }
            SendError(vm)
            next?.let { NextClassCard(vm, it, now) }
            AddDetails(vm, user, openMe)
            next?.let { s -> SequenceCard(vm, s) { sequence = true } }
            if (home.batch != null) NextDays(home.sessions, now)
            if (home.later && home.recent.any { it.id != asked?.id }) EarlierClassesRow(home.toTell(asked, vm.classesAside)) { earlier = true }
            QuickTiles(vm, home)
        }
    }
}

/** The newest class that is over, and one question: were you there, where the student did not check in (they may have joined
 *  from the class's message); then how it went, which can wait, as it does for the classes before it ([EarlierClassesRow]). Once said: that it can still be changed, or that the teacher
 *  has added poses since. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecentClassCard(vm: AppViewModel, c: RecentClass, canComeLater: Boolean, say: () -> Unit) {
    val (s, said) = c.session to (c.said != null)
    val added = if (said) vm.posesAdded(s) else 0
    SectionCard(tint = if (said && added == 0) Palette.mossLight else Palette.saffronLight) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(if (said) R.string.told_teacher else if (s.checkedIn) R.string.how_did_it_go else R.string.were_you_in_class, LocalTeacher.current),
                    style = MaterialTheme.typography.titleMedium)
                val line = when {
                    added > 0 -> pluralStringResource(R.plurals.poses_added, added, LocalTeacher.current, added)
                    said -> stringResource(R.string.change_until, momentLabel(c.closesAt, midSentence = true))
                    else -> "${s.batch.name} · ${momentLabel(s.startsAt)}"
                }
                Text(line, style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                if (vm.afterNotSent(s.id)) NotSent()
            }
            if (said && added == 0) TextButton(onClick = say) { Text(stringResource(R.string.change)) }
        }
        when {
            said && added == 0 -> Unit
            said -> Button(onClick = say, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.tell_teacher, LocalTeacher.current)) }
            else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // A server that cannot be told of coming alone learns it with how the class went.
                val yes = { if (s.checkedIn || !canComeLater) say() else vm.cameTo(c, true) }
                Button(onClick = yes, modifier = Modifier.heightIn(min = 52.dp)) {
                    Text(if (s.checkedIn) stringResource(R.string.tell_teacher, LocalTeacher.current) else stringResource(R.string.i_was_there))
                }
                TextButton(onClick = { vm.putAside(s.id) }, modifier = Modifier.heightIn(min = 52.dp)) {
                    Text(stringResource(if (s.checkedIn) R.string.later else R.string.not_this_time))
                }
            }
        }
    }
}

/** The next class: its batch, when it is, and Join. Its check-in (the mood before) is offered from an hour before it, with
 *  or without a link: Join asks it, then opens the class at once while the check-in goes in the background; with no link
 *  yet, the faces are shown as they are. */
@Composable
private fun NextClassCard(vm: AppViewModel, s: ClassSession, now: Instant) {
    val context = LocalContext.current
    var askMood by rememberSaveable(s.id) { mutableStateOf(false) }
    val live = now >= s.startsAt && now < s.endsAt
    // The "before" check-in opens an hour before class, as the server allows; earlier, Join just opens the link.
    val checkinOpen = now >= s.startsAt.minusSeconds(60 * 60) && now <= s.endsAt
    val link = s.meetLink
    Surface(color = Palette.moss, contentColor = Color.White, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Box {
            if (!largeFont()) Image(painterResource(R.drawable.figure_seated), null, Modifier.align(Alignment.TopEnd).padding(top = 43.dp, end = 14.dp).size(96.dp))
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.heightIn(min = 26.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.next_class), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = Palette.mossLight)
                    if (live) Pill(stringResource(R.string.live_now), Palette.rust, Color.White)
                    else if (s.startsAt < now.plusSeconds(24 * 3600)) Pill(stringResource(R.string.in_time, untilLabel(now, s.startsAt)), Palette.rust, Color.White)
                }
                Column(Modifier.fillMaxWidth(if (largeFont()) 1f else 0.6f).heightIn(min = 64.dp)) {
                    Text(s.batch.name, style = MaterialTheme.typography.headlineSmall)
                    val times = timeLines(s.startsAt)
                    Text("${dayLabel(s.startsAt)} · ${times.first()}", style = MaterialTheme.typography.bodyLarge, color = Palette.mossLight)
                    times.drop(1).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.mossLight) }
                    if (s.checkedIn) Text(stringResource(R.string.checked_in), style = MaterialTheme.typography.labelMedium, color = Color.White)
                }
                if (vm.checkinNotSent(s.id)) NotSent(Palette.mossLight)
                if (askMood || link == null && checkinOpen && !s.checkedIn) {
                    SectionCard {
                        Text(stringResource(R.string.how_feel_before), style = MaterialTheme.typography.titleMedium)
                        MoodPicker(null) { mood ->
                            vm.checkIn(s.id, mood)
                            askMood = false
                            link?.let { openLink(context, it) }
                        }
                        if (link != null) TextButton(onClick = { askMood = false; openLink(context, link) }) { Text(stringResource(R.string.skip)) }
                    }
                }
                if (link == null) {
                    Text(stringResource(R.string.link_soon), style = MaterialTheme.typography.bodyMedium, color = Palette.mossLight)
                } else if (!askMood) {
                    Button(
                        onClick = { if (s.checkedIn || !checkinOpen) openLink(context, link) else askMood = true },
                        colors = ButtonDefaults.buttonColors(containerColor = Palette.saffron),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Icon(Icons.Filled.Videocam, null)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.join_class), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** What the phone still lacks of a student for the teacher, a photo, a few details or both, until it is given or the card
 *  closed: then it stays closed. */
@Composable
private fun AddDetails(vm: AppViewModel, user: User, openMe: () -> Unit) {
    if (vm.detailsCardClosed) return
    LaunchedEffect(Unit) { vm.readIntakeQuietly() }
    val photo = user.canHavePhoto && user.photoAt == null
    val details = vm.intakeRead && vm.intake == null && !user.isWaiting // one still waiting is asked on the card above
    if (!photo && !details) return
    Surface(onClick = openMe, color = Palette.saffronLight, shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, Palette.line)) {
        Row(Modifier.padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (photo) Icons.Filled.AddAPhoto else Icons.Filled.Info, null, tint = Palette.rust)
            Text(stringResource(if (photo && details) R.string.add_photo_details else if (photo) R.string.add_photo else R.string.add_details),
                Modifier.weight(1f).padding(horizontal = 10.dp), style = MaterialTheme.typography.labelLarge)
            IconButton(onClick = vm::closeDetailsCard) { Icon(Icons.Filled.Close, stringResource(R.string.close), Modifier.size(20.dp), tint = Palette.muted) }
        }
    }
}

@Composable
private fun sequenceTitle(s: ClassSession): String {
    val today = daysFromToday(s.startsAt, Instant.now(), ZoneId.systemDefault()) == 0L
    return stringResource(if (today) R.string.sequence_today else R.string.sequence_next)
}

/** The next class's sequence in one line and a few of its poses; a tap opens it. */
@Composable
private fun SequenceCard(vm: AppViewModel, s: ClassSession, open: () -> Unit) {
    val curricula = vm.curricula ?: return
    val plan = curricula.planOf(s) ?: return
    Surface(onClick = open, color = Palette.paper, shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, Palette.line)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column {
                    Text(sequenceTitle(s), style = MaterialTheme.typography.titleMedium)
                    Text(pluralStringResource(R.plurals.steps, plan.items.size, plan.items.size), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
                    if (s.sequence != null) SequenceChanged()
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val poses = plan.items.map { it.item }.distinct().sortedBy { curricula.library[it]?.type != "asana" }.take(5)
                    poses.forEach { PosePicture(it, Modifier.weight(1f).widthIn(max = 56.dp), s.curriculum) }
                }
            }
            Chevron()
        }
    }
}

/** The next seven days on the student's own calendar, those with a class filled in. A tap on one says when the class is,
 *  here and, abroad, in India. */
@Composable
private fun NextDays(sessions: List<ClassSession>, now: Instant) {
    val zone = ZoneId.systemDefault()
    val today = now.atZone(zone).toLocalDate()
    val classes = sessions.groupBy { it.startsAt.atZone(zone).toLocalDate() }
    var open by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.next_days), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        Row(Modifier.wider(8.dp)) {
            (0L..6L).map(today::plusDays).forEach { date ->
                DayAhead(date, today, classes[date].orEmpty(), open == date, Modifier.weight(1f)) { open = date.takeIf { open != date } }
            }
        }
        open?.let { classes[it] }?.forEach { s ->
            Text("${s.batch.name} · ${dayLabel(s.startsAt)} · ${timeLabel(s.startsAt)} · ${stringResource(R.string.minutes, s.minutes)}",
                Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun DayAhead(date: LocalDate, today: LocalDate, classes: List<ClassSession>, open: Boolean, modifier: Modifier, tap: () -> Unit) {
    val on = classes.isNotEmpty()
    val spoken = listOfNotNull(dateFormat("EEEE d MMMM").format(date), stringResource(R.string.today).takeIf { date == today },
        if (on) stringResource(R.string.mark_class) + " " + classes.map { timeLabel(it.startsAt) }.joinToString(", ") else null).joinToString(". ")
    Column(
        modifier.clip(MaterialTheme.shapes.small).then(if (on) Modifier.clickable(role = Role.Button, onClick = tap) else Modifier)
            .background(if (open) Palette.mossLight else Color.Transparent).clearAndSetSemantics { contentDescription = spoken; if (on) onClick { tap(); true } }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FitText(dateFormat("EEE").format(date), Modifier.padding(horizontal = 2.dp), MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), Palette.muted)
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            if (date == today) Box(Modifier.size(44.dp).border(2.dp, Palette.saffron, CircleShape))
            Box(Modifier.size(36.dp).background(if (on) Palette.moss else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                FitText(dateFormat("d").format(date), style = MaterialTheme.typography.labelLarge, color = if (on) Color.White else Palette.muted)
            }
        }
    }
}

/** As wide again on both sides by [by]: a row of seven, each then wide enough to tap. */
private fun Modifier.wider(by: Dp) = layout { measurable, constraints ->
    val extra = by.roundToPx()
    val placed = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + 2 * extra, minWidth = constraints.maxWidth + 2 * extra))
    layout(constraints.maxWidth, placed.height) { placed.place(-extra, 0) }
}

/** The class's group, where the teacher gave its link; the classes in the phone's calendar; the reminder before each. */
@Composable
private fun QuickTiles(vm: AppViewModel, home: Home) {
    val context = LocalContext.current
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        home.groupLink?.let { link -> QuickTile(Icons.Filled.Groups, stringResource(R.string.class_group), Modifier.weight(1f)) { openLink(context, link) } }
        if (home.batch != null) {
            QuickTile(if (vm.inCalendar) Icons.Filled.EventAvailable else Icons.Filled.Event, stringResource(R.string.calendar), Modifier.weight(1f)) { sheet = "calendar" }
            QuickTile(Icons.Filled.Notifications, stringResource(R.string.reminder), Modifier.weight(1f)) { sheet = "reminder" }
        }
    }
    when (sheet) {
        "calendar" -> CalendarSheet(vm) { sheet = null }
        "reminder" -> ReminderSheet(vm) { sheet = null }
    }
}

@Composable
private fun QuickTile(icon: ImageVector, words: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick, modifier.fillMaxHeight(), color = Palette.paper, shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, Palette.line)) {
        Column(Modifier.padding(horizontal = 4.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, Modifier.size(26.dp), tint = Palette.moss)
            WholeWords(words, Modifier.fillMaxWidth(), MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp), textAlign = TextAlign.Center)
        }
    }
}

/** On a card whose answer waits on the phone, a try having failed: it goes by itself once the studio can be reached. */
@Composable
fun NotSent(color: Color = Palette.muted) {
    Text(stringResource(R.string.not_sent), style = MaterialTheme.typography.bodyMedium, color = color)
}

/** Why something sent in the background was refused (a check-in, what was said after class): here until read. */
@Composable
fun SendError(vm: AppViewModel) {
    vm.sendError?.let { code ->
        SectionCard(tint = Palette.saffronLight) {
            Text(errorText(code), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = { vm.sendError = null }) { Text(stringResource(R.string.ok)) }
        }
    }
}

/** For a student the teacher has yet to place in a batch: Today and Practice say so. The card names the batch the
 *  student asked for, with when it meets, and lets them ask for another until the teacher confirms; one who has asked
 *  for none (their account is from before the batches went by day and time) is asked to choose. The answers about
 *  themselves are offered too, and are theirs to give or not: nothing waits on them. */
@Composable
fun WaitingCard(vm: AppViewModel, tellAbout: () -> Unit) {
    val user = vm.home?.user ?: vm.user ?: return
    val batches = vm.home?.studio?.batches.orEmpty()
    val asked = batches.firstOrNull { it.key == user.preferredBatch }
    var changing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.readIntakeQuietly() }
    SectionCard(tint = Palette.saffronLight) {
        Text(stringResource(R.string.pending_title, LocalTeacher.current), style = MaterialTheme.typography.titleMedium)
        if (asked != null) {
            Column {
                Text(stringResource(R.string.waiting_asked, asked.name), style = MaterialTheme.typography.bodyLarge)
                batchTimeLines(asked).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.muted) }
            }
            Text(stringResource(R.string.waiting_body, LocalTeacher.current), style = MaterialTheme.typography.bodyMedium)
        } else {
            Text(stringResource(R.string.waiting_choose, LocalTeacher.current), style = MaterialTheme.typography.bodyMedium)
        }
        if (batches.isNotEmpty() && (asked == null || changing)) {
            val saving = batches.firstOrNull { vm.saving("prefer:${it.key}") }?.key
            BatchChoices(batches, asked?.key, enabled = saving == null, saving = saving) { key ->
                if (key == asked?.key) changing = false else vm.askForBatch(key) { changing = false }
            }
        } else if (batches.size > 1) {
            TextButton(onClick = { changing = true }) { Text(stringResource(R.string.change_batch)) }
        }
        // Once answered, the answers can be changed or added to.
        val words = if (vm.intake != null) R.string.change_about_you else R.string.tell_about_you
        LesserButton(stringResource(words, LocalTeacher.current), onClick = tellAbout)
    }
}
