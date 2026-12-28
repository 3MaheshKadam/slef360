package dev.focusforge.app.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

private const val STEPS = 3

val Permissions.stepsDone: Int
    get() = listOf(accessibilityOn && blockerRunning, usageAccess, notifications).count { it }

val Permissions.isSetUp: Boolean get() = stepsDone == STEPS

/** One missing step at a time, with one clear button. Gone once everything is on. */
@Composable
fun SetupPanel(permissions: Permissions, sessionRunning: Boolean) {
    if (permissions.isSetUp) return
    val context = LocalContext.current
    val askNotifications = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        // After two refusals Android stops asking, so the settings page is the only way left.
        if (!granted) context.open(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
        )
    }
    var greyedOut by rememberSaveable { mutableStateOf(false) }
    val blockerOff = !permissions.accessibilityOn || !permissions.blockerRunning
    val colors = MaterialTheme.colorScheme
    val urgent = blockerOff && sessionRunning

    Panel(
        Modifier.animateContentSize(),
        color = if (urgent) colors.errorContainer else colors.primaryContainer,
    ) {
        Text(
            if (urgent) "Blocking has stopped" else "Finish setting up: ${permissions.stepsDone} of $STEPS done",
            style = MaterialTheme.typography.titleLarge,
        )
        when {
            !permissions.accessibilityOn -> {
                Text(
                    "Turn on the app blocker. On the next screen open Installed apps, choose FocusForge " +
                        "app blocker and switch it on.",
                )
                Text(
                    "It sees which app is in front. In Discipline Mode it also checks whether Reels or " +
                        "Shorts is open. It never saves or sends what is on your screen.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                StepButton("Turn on app blocker") { context.open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
                if (greyedOut) {
                    Text("Open App info, tap the three dots at the top, choose Allow restricted settings, then come back.")
                    InlineAction("Open App info") {
                        context.open(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null),
                            ),
                        )
                    }
                } else {
                    InlineAction("The switch is greyed out") { greyedOut = true }
                }
            }
            !permissions.blockerRunning -> {
                Text("The app blocker is switched on, but Android has not started it. Switch it off and on again.")
                StepButton("Open Accessibility") { context.open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            }
            !permissions.usageAccess -> {
                Text(
                    "Allow screen time. On the next screen, called Usage data access, find FocusForge and " +
                        "switch it on. Screen time and daily limits need it, and the figures stay on this phone.",
                )
                StepButton("Allow screen time") { context.open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
            }
            else -> {
                Text("Allow notifications, to see the time left and when a routine starts or a session ends.")
                StepButton("Allow notifications") { askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }
        }
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth()) { Text(label) }
}

private fun Context.open(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}
