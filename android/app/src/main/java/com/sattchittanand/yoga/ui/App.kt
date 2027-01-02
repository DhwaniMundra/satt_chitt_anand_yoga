package com.sattchittanand.yoga.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarViewWeek
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.repeatOnLifecycle
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.clips.ClipsViewModel
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.delay

/** A tab; its [icon] null for the studio's own lotus. */
private data class Tab(val key: String, val label: Int, val icon: ImageVector?)

private val STUDENT_TABS = listOf(
    Tab("today", R.string.tab_today, Icons.Filled.WbSunny),
    Tab("practice", R.string.tab_practice, Icons.Filled.SelfImprovement),
    Tab("studio", R.string.tab_studio, null),
    Tab("ask", R.string.tab_ask, Icons.Filled.ChatBubble),
    Tab("me", R.string.tab_me, Icons.Filled.Person),
)
private val TEACHER_TABS = listOf(
    Tab("insights", R.string.tab_insights, Icons.Filled.Insights),
    Tab("batches", R.string.tab_batches, Icons.Filled.CalendarViewWeek),
    Tab("students", R.string.tab_students, Icons.Filled.Groups),
    Tab("library", R.string.tab_library, Icons.Filled.VideoLibrary),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun App(vm: AppViewModel, onLanguage: (String) -> Unit) {
    val user = vm.user
    // The cursor leaves its field as the keyboard closes. Android opens the keyboard again for a field with the cursor
    // when the app comes back to the front, over the tabs and whatever the person came back for.
    val focus = LocalFocusManager.current
    val typing = WindowInsets.isImeVisible
    LaunchedEffect(typing) { if (!typing) focus.clearFocus() }
    CompositionLocalProvider(LocalTeacher provides vm.words().teacher) {
        when {
            user != null -> if (user.status == "rejected") Closed(vm) else Main(vm, user.isTeacher, onLanguage)
            // Never the sign-up form for someone signed in: once a call has failed, why.
            vm.signedIn && !vm.busy && vm.error != null -> Unreachable(vm)
            // Signing in, and the wait for the first screen, breathe over the form, which keeps what was typed for a
            // refusal; one breath from the tap to the first screen.
            else -> Box(Modifier.fillMaxSize()) {
                if (!vm.signedIn) WelcomeScreen(vm, onLanguage)
                if ((vm.signedIn || vm.signingIn) && !vm.restoring) BreathingWait(vm.signingIn, vm.waitSince)
            }
        }
    }
}

@Composable
private fun Main(vm: AppViewModel, teacher: Boolean, onLanguage: (String) -> Unit, clips: ClipsViewModel = viewModel()) {
    val tabs = if (teacher) TEACHER_TABS else STUDENT_TABS
    var tab by rememberSaveable(teacher) { mutableStateOf(tabs.first().key) }
    var again by rememberSaveable { mutableIntStateOf(0) } // a tab tapped again goes back to its first screen
    val pages = rememberSaveable(saver = Pages.Saver) { Pages() } // the teacher's, opened over a tab
    val snackbar = remember { SnackbarHostState() }
    val error = vm.error?.let { errorText(it) }

    LaunchedEffect(vm.openTab) {
        vm.openTab?.let { wanted -> if (tabs.any { it.key == wanted }) tab = wanted }
        vm.openTab = null
    }
    LaunchedEffect(vm.notice) { vm.notice?.let { snackbar.showSnackbar(it); vm.notice = null } }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { clips.refresh() } // the teacher may have given a pose a video since
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(Unit) { // what this phone has yet to send, every two minutes while the app is in front
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                delay(2 * 60_000)
                vm.sendWaiting()
            }
        }
    }
    LaunchedEffect(vm.error, tab) { if (error != null && vm.error !in FORM_ERRORS) snackbar.showSnackbar(error) }

    val practising = tab == "practice" && vm.solo != null // one pose at a time takes the whole screen
    if (teacher) NewPassword(vm)
    Scaffold(
        // Above the button at the foot of a teacher's page, which may be the one to tap next: Share, say.
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = if (pages.top == null) 0.dp else 72.dp)) },
        bottomBar = {
            if (!practising && pages.top == null) NavigationBar(containerColor = Palette.paper) {
                tabs.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t.key,
                        onClick = { if (tab == t.key) again++ else tab = t.key; vm.error = null },
                        icon = { if (t.icon != null) Icon(t.icon, null) else Icon(painterResource(R.drawable.lotus), null, Modifier.size(24.dp)) },
                        label = { FitText(stringResource(t.label)) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = Palette.mossLight, selectedIconColor = Palette.moss,
                            selectedTextColor = Palette.moss, unselectedIconColor = Palette.muted, unselectedTextColor = Palette.muted),
                    )
                }
            }
        },
    ) { padding ->
        // The screen ends above the keyboard while it is open (edge to edge, adjustResize alone does not do it), so
        // the Ask box and the other text fields stay in sight as the student types.
        // The studio's page has a colour of its own, which also lies behind the phone's status bar.
        val ground = if (tab == "studio") Palette.clay else Palette.cream
        Box(Modifier.background(ground).padding(padding).consumeWindowInsets(padding).imePadding()) {
            Column {
                vm.shownFrom?.let { ShownFrom(it, vm::refresh) }
                Box(Modifier.weight(1f)) {
                    key(tab, again) {
                        when (tab) {
                            "today" -> TodayScreen(vm) { tab = "me" }
                            "practice" -> PracticeScreen(vm)
                            "ask" -> AskScreen(vm)
                            "me" -> MeScreen(vm, onLanguage)
                            "studio" -> StudioScreen(vm)
                            else -> OverTab(pages, { TeacherPage(vm, pages, it, onLanguage) }) {
                                when (tab) {
                                    "insights" -> InsightsTab(vm, pages) { tab = "students" }
                                    "batches" -> BatchesTab(vm, pages)
                                    "students" -> StudentsTab(vm, pages)
                                    "library" -> LibraryTab(vm, pages)
                                }
                            }
                        }
                    }
                }
            }
            // A read takes a second or more, and the screens are read again behind what they show: a thin line over the
            // top says so and moves nothing. A pull of the Today tab shows its own spinner, and a write its own button.
            if (vm.loading || vm.refreshing && !vm.pulling) {
                val updating = stringResource(R.string.updating)
                LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter).semantics { contentDescription = updating }, color = Palette.moss)
            }
        }
    }
}

/** The screens show what was read at [at] (epoch ms), as the studio could not be reached since: one calm line, on the
 *  phone's own clock ("at 7:42 AM", or with its day when not today), and Try again. */
@Composable
private fun ShownFrom(at: Long, retry: () -> Unit) {
    val moment = Instant.ofEpochMilli(at)
    val time = dateFormat("h:mm a").format(moment.atZone(ZoneId.systemDefault()))
    val sameDay = daysFromToday(moment, Instant.now(), ZoneId.systemDefault()) == 0L
    Row(Modifier.fillMaxWidth().background(Palette.saffronLight).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.shown_from, if (sameDay) time else "${dayLabel(moment, midSentence = true)} $time"), Modifier.weight(1f).padding(vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium, color = Palette.ink)
        TextButton(onClick = retry) { Text(stringResource(R.string.try_again)) }
    }
}

/** Signed in, but the first screen could not be read: why, and try again, here or on coming back to the app. */
@Composable
private fun Unreachable(vm: AppViewModel) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        BrandHeader(large = true)
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.unreachable), style = MaterialTheme.typography.titleLarge)
        val why = vm.error?.takeIf { it != "network" }?.let { errorText(it) } // the server answered, but not with the screen
        Text(why ?: stringResource(R.string.unreachable_help), style = MaterialTheme.typography.bodyMedium, color = Palette.muted,
            textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Button(onClick = vm::refresh, enabled = !vm.busy) { Text(stringResource(R.string.try_again)) }
    }
}

/** A student the teacher removed: one plain line, and Log out. */
@Composable
private fun Closed(vm: AppViewModel) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        BrandHeader(large = true)
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.closed_account, LocalTeacher.current), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = vm::logout) { Text(stringResource(R.string.logout)) }
    }
}

