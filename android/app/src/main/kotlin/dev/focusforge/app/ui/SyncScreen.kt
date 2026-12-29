package dev.focusforge.app.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SyncScreen(model: SyncViewModel) {
    val state by model.state.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Panel { if (state.isConnected) Connected(state, model) else NotConnected(state, model) }
    }
}

@Composable
private fun Connected(state: SyncUi, model: SyncViewModel) {
    val context = LocalContext.current
    Text(if (state.isBusy) "Syncing" else state.note, style = MaterialTheme.typography.titleLarge)
    state.problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Muted("Syncs about every 30 minutes")
    Button(model::syncNow, Modifier.fillMaxWidth().height(56.dp), enabled = !state.isBusy) { Text("Sync now") }
    InlineAction("Open dashboard") { context.browse(state.cloud.address) }
    InlineAction("Disconnect") { model.disconnect() }
}

/** The user agrees here and once more in the browser. */
@Composable
private fun NotConnected(state: SyncUi, model: SyncViewModel) {
    val context = LocalContext.current
    var typed by rememberSaveable { mutableStateOf<String?>(null) }
    var isWrong by rememberSaveable { mutableStateOf(false) }
    val address = typed ?: state.cloud.address.removePrefix("https://")
    Text("Web dashboard", style = MaterialTheme.typography.titleLarge)
    state.problem?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Text("Sends sessions, topics with notes, goals, routines and daily screen time totals")
    Muted("App names and what is on your screen stay on this phone")
    OutlinedTextField(
        value = address,
        onValueChange = {
            typed = it
            isWrong = false
        },
        label = { Text("Dashboard address") },
        placeholder = { Text("example.vercel.app") },
        supportingText = if (isWrong) ({ Text("This is not a web address") }) else null,
        isError = isWrong,
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        onClick = { model.connect(address) { page -> isWrong = page == null || !context.browse(page) } },
        enabled = !state.isBusy && address.isNotBlank(),
        modifier = Modifier.fillMaxWidth().height(56.dp),
    ) { Text(if (state.isBusy) "Connecting" else "Connect") }
}

private fun Context.browse(address: String): Boolean =
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address)))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
