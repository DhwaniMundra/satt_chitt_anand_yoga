package com.sattchittanand.yoga.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.sattchittanand.yoga.AppViewModel
import com.sattchittanand.yoga.ClassCalendar
import com.sattchittanand.yoga.R
import com.sattchittanand.yoga.Reminders

/** A refusal that comes this soon after the question (elapsed ms) came from the phone, not from the student: Android
 *  no longer shows its question once it has been refused twice. */
private const val NO_QUESTION_MS = 500L

/** Whether the phone shows the app's notifications ([allowed]), and the way to ask for them: [ask] with true after a tap,
 *  which opens the phone's settings where the phone no longer asks itself. */
class Notices(val allowed: Boolean, val ask: (byTap: Boolean) -> Unit)

/** The app's notifications as they stand, by [can]; looked at again on coming back from the phone's settings or from its
 *  question. [changed] runs when that has changed. */
@Composable
fun rememberNotices(can: (Context) -> Boolean, changed: () -> Unit = {}): Notices {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(can(context)) }
    var askedAt by rememberSaveable { mutableLongStateOf(0L) }
    var askedByTap by rememberSaveable { mutableStateOf(false) }
    val question = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = can(context)
        changed()
        if (!granted && askedByTap && SystemClock.elapsedRealtime() - askedAt < NO_QUESTION_MS) openNotificationSettings(context)
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val now = can(context)
            if (now != allowed) {
                allowed = now
                changed()
            }
        }
    }
    return Notices(allowed) { byTap ->
        val asks = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (asks) {
            askedByTap = byTap
            askedAt = SystemClock.elapsedRealtime()
            question.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (byTap) {
            openNotificationSettings(context) // switched off in the phone's settings: only there can it be switched on
        }
    }
}

/** Asks for the notifications the reminders need, once, when the student's classes first show. */
@Composable
fun AskOnceForReminders(vm: AppViewModel) {
    val notices = rememberNotices(Reminders::canNotify, vm::remindAgain)
    LaunchedEffect(Unit) {
        if (!notices.allowed && vm.reminderLead > 0 && !vm.prefs.askedNotifications) {
            vm.prefs.askedNotifications = true
            notices.ask(false)
        }
    }
}

/** How long before class the phone reminds, in a few letters: "30 min", or "Off", also while the phone shows none of the
 *  app's notifications. */
@Composable
fun reminderLabel(vm: AppViewModel): String {
    val lead = if (rememberNotices(Reminders::canNotify, vm::remindAgain).allowed) vm.reminderLead else 0
    return if (lead == 0) stringResource(R.string.reminder_off) else stringResource(R.string.minutes, lead)
}

/** The reminder before each class, switched off or set 10, 30 or 60 minutes ahead. Nothing of it goes to the studio. While
 *  the phone shows none of the app's notifications, the choice shows as Off, with one line saying why. */
@Composable
fun ReminderSheet(vm: AppViewModel, close: () -> Unit) {
    val notices = rememberNotices(Reminders::canNotify, vm::remindAgain)
    Sheet(stringResource(R.string.remind_before), close) {
        val leads = Reminders.LEADS
        Choices(
            leads.map { if (it == 0) stringResource(R.string.reminder_off) else stringResource(R.string.minutes, it) },
            leads.indexOf(if (notices.allowed) vm.reminderLead else 0).takeIf { it >= 0 },
        ) { i ->
            vm.remindBefore(leads[i])
            if (leads[i] > 0 && !notices.allowed) notices.ask(true)
        }
        if (!notices.allowed && vm.reminderLead > 0) {
            Text(stringResource(R.string.reminders_blocked), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { notices.ask(true) }) { Text(stringResource(R.string.allow_notifications)) }
        }
    }
}

/** The student's classes in the phone's calendar, as one repeating entry fixed to India's time, which the calendar then
 *  shows at the right time wherever the phone is and through every change of its clocks: added here, or taken out again.
 *  The calendar is asked for when the student taps to add them; refused, one line says what the app needs, and the next
 *  tap asks again, or opens the phone's settings for the app when the phone no longer asks. */
@Composable
fun CalendarSheet(vm: AppViewModel, close: () -> Unit) {
    val batch = vm.home?.batch ?: return
    val context = LocalContext.current
    var refused by rememberSaveable { mutableStateOf(false) }
    var askedAt by rememberSaveable { mutableLongStateOf(0L) }
    val add = {
        vm.addToCalendar()
        close()
    }
    val question = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refused = !vm.calendarAllowed
        if (!refused) add() else if (SystemClock.elapsedRealtime() - askedAt < NO_QUESTION_MS) openAppSettings(context)
    }
    Sheet(stringResource(R.string.class_times_title), close) {
        Column {
            Text(batch.name, style = MaterialTheme.typography.titleMedium)
            batchTimeLines(batch).forEach { Text(it, style = MaterialTheme.typography.bodyLarge, color = Palette.muted) }
        }
        if (vm.inCalendar) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.CheckCircle, null, tint = Palette.moss)
                Text(stringResource(R.string.in_calendar), style = MaterialTheme.typography.bodyLarge, color = Palette.moss)
            }
            OutlinedButton(onClick = { vm.removeFromCalendar(); close() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.remove_from_calendar)) }
        } else if (vm.canAddToCalendar) {
            Text(stringResource(R.string.calendar_help), style = MaterialTheme.typography.bodyMedium)
            Button(
                onClick = {
                    if (vm.calendarAllowed) {
                        add()
                    } else {
                        askedAt = SystemClock.elapsedRealtime()
                        question.launch(ClassCalendar.PERMISSIONS)
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Icon(Icons.Filled.Event, null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.add_to_calendar))
            }
            if (refused && !vm.calendarAllowed) Text(stringResource(R.string.calendar_blocked), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** When several calendars on the phone could take the classes: which. */
@Composable
fun CalendarChoice(vm: AppViewModel) {
    val calendars = vm.calendarChoices ?: return
    AlertDialog(
        onDismissRequest = { vm.calendarChoices = null },
        title = { Text(stringResource(R.string.calendar_which)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                calendars.forEach { calendar ->
                    TextButton(onClick = { vm.addToCalendar(calendar.id) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(calendar.name, style = MaterialTheme.typography.bodyLarge, color = Palette.ink)
                            if (calendar.account.isNotEmpty() && calendar.account != calendar.name) {
                                Text(calendar.account, style = MaterialTheme.typography.labelMedium, color = Palette.muted)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { vm.calendarChoices = null }) { Text(stringResource(R.string.cancel)) } },
    )
}

/** The phone's settings for this app's notifications, where a student who refused them can allow them after all. */
private fun openNotificationSettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
    } catch (_: ActivityNotFoundException) {
    }
}

/** The phone's settings for this app, where its permissions are: for a student who refused the calendar and is no
 *  longer asked. */
private fun openAppSettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
    } catch (_: ActivityNotFoundException) {
    }
}
