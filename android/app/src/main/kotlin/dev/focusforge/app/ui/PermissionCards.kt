package dev.focusforge.app.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Shows only what is missing, each with its own reason. */
@Composable
fun PermissionCards(permissions: Permissions, sessionRunning: Boolean) {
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

    if (!permissions.accessibilityOn) {
        PermissionCard(
            title = if (sessionRunning) "Blocking has stopped" else "Turn on the app blocker",
            reason = "Accessibility tells FocusForge which app is in front, so it can cover the ones you " +
                "block. In Discipline Mode it also checks whether Reels or Shorts is open. It never saves or " +
                "sends what is on your screen. If the switch is greyed out, open App " +
                "info, tap the three dots and choose Allow restricted settings.",
            urgent = sessionRunning,
            "Open Accessibility" to { context.open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
            "Open App info" to {
                context.open(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null),
                    ),
                )
            },
        )
    } else if (!permissions.blockerRunning) {
        PermissionCard(
            title = "The app blocker is not running",
            reason = "It is switched on, but Android has not started it. Turn it off and on again.",
            urgent = true,
            "Open Accessibility" to { context.open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
        )
    }
    if (!permissions.usageAccess) {
        PermissionCard(
            title = "Show screen time",
            reason = "Usage Access lets FocusForge add up how long each app was open today. The figures " +
                "stay on this phone. Blocking works without it.",
            urgent = false,
            "Open Usage Access" to { context.open(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
        )
    }
    if (!permissions.notifications) {
        PermissionCard(
            title = "Show the timer in notifications",
            reason = "You will see the time left, and hear when a session ends.",
            urgent = false,
            "Allow notifications" to { askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) },
        )
    }
}

@Composable
private fun PermissionCard(
    title: String,
    reason: String,
    urgent: Boolean,
    vararg actions: Pair<String, () -> Unit>,
) {
    val colors = MaterialTheme.colorScheme
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (urgent) colors.errorContainer else colors.surfaceContainer,
            contentColor = if (urgent) colors.onErrorContainer else colors.onSurface,
        ),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(reason, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
            FlowRow {
                actions.forEach { (label, onClick) ->
                    TextButton(onClick = onClick) { Text(label) }
                }
            }
        }
    }
}

private fun Context.open(intent: Intent) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}
