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
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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

/** The student's classes on the phone's own clock, so that no one works a time out from India's themselves: when the
 *  batch meets, here and, abroad, in India too; the classes as one repeating entry in the phone's calendar, fixed to
 *  India's time, which the calendar then shows at the right time wherever the phone is and through every change of
 *  its clocks; and the reminder before each class, switched off or set 10, 30 or 60 minutes ahead. Nothing here goes
 *  to the studio. Shown to a student in a batch, on Today and on Me.
 *
 *  The calendar is asked for when the student taps to add the classes; refused, one line says what the app needs, and
 *  the next tap asks again, or opens the phone's settings for the app when the phone no longer asks. Notifications are
 *  asked for once, the first time this shows with reminders on, and again whenever the student switches a reminder on
 *  or taps Allow; when the phone no longer asks, its settings open on the app's notifications instead. While they are
 *  not allowed, the choice shows as Off, with one line saying why. */
@Composable
fun ClassTimesCard(vm: AppViewModel) {
    val batch = vm.home?.batch ?: return
    val context = LocalContext.current
    var calendarRefused by rememberSaveable { mutableStateOf(false) }
    var calendarAskedAt by rememberSaveable { mutableLongStateOf(0L) }
    val calendarAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        calendarRefused = !vm.calendarAllowed
        if (!calendarRefused) vm.addToCalendar()
        else if (SystemClock.elapsedRealtime() - calendarAskedAt < NO_QUESTION_MS) openAppSettings(context)
    }

    var canNotify by remember { mutableStateOf(Reminders.canNotify(context)) }
    var askedAt by rememberSaveable { mutableLongStateOf(0L) }
    var askedByTap by rememberSaveable { mutableStateOf(false) }
    val notifyAsk = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        canNotify = Reminders.canNotify(context)
        vm.remindAgain()
        if (!granted && askedByTap && SystemClock.elapsedRealtime() - askedAt < NO_QUESTION_MS) openNotificationSettings(context)
    }
    val allow = { byTap: Boolean ->
        val ask = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (ask) {
            askedByTap = byTap
            askedAt = SystemClock.elapsedRealtime()
            notifyAsk.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (byTap) {
            openNotificationSettings(context) // switched off in the phone's settings: only there can it be switched on
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) { // coming back from the phone's settings, or from its question
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val can = Reminders.canNotify(context)
            if (can != canNotify) {
                canNotify = can
                vm.remindAgain()
            }
        }
    }
    LaunchedEffect(Unit) {
        if (!canNotify && vm.reminderLead > 0 && !vm.prefs.askedNotifications) {
            vm.prefs.askedNotifications = true
            allow(false)
        }
    }

    SectionCard {
        Label(stringResource(R.string.class_times_title))
        Column {
            Text(batch.name, style = MaterialTheme.typography.titleMedium)
            batchTimeLines(batch).forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = Palette.muted) }
        }
        Text(stringResource(R.string.class_times_help), style = MaterialTheme.typography.bodyMedium, color = Palette.muted)
        if (vm.inCalendar) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("✓ " + stringResource(R.string.in_calendar), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = Palette.moss)
                TextButton(onClick = vm::removeFromCalendar) { Text(stringResource(R.string.remove_from_calendar)) }
            }
        } else if (vm.canAddToCalendar) {
            Button(
                onClick = {
                    if (vm.calendarAllowed) {
                        calendarRefused = false // allowed meanwhile, in the phone's settings
                        vm.addToCalendar()
                    } else {
                        calendarAskedAt = SystemClock.elapsedRealtime()
                        calendarAsk.launch(ClassCalendar.PERMISSIONS)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Event, null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.add_to_calendar))
            }
            if (calendarRefused) Text(stringResource(R.string.calendar_blocked), style = MaterialTheme.typography.bodyMedium)
        }
        HorizontalDivider(color = Palette.line)
        Label(stringResource(R.string.remind_before))
        val leads = Reminders.LEADS
        val blocked = !canNotify && vm.reminderLead > 0
        Choices(
            leads.map { if (it == 0) stringResource(R.string.reminder_off) else stringResource(R.string.minutes, it) },
            leads.indexOf(if (canNotify) vm.reminderLead else 0).takeIf { it >= 0 },
        ) { i ->
            vm.remindBefore(leads[i])
            if (leads[i] > 0 && !canNotify) allow(true)
        }
        if (blocked) {
            Text(stringResource(R.string.reminders_blocked), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { allow(true) }) { Text(stringResource(R.string.allow_notifications)) }
        }
    }

    vm.calendarChoices?.let { calendars -> // several calendars could take the classes: which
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
