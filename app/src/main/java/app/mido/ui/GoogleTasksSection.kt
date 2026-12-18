package app.mido.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.mido.google.GoogleAuth
import app.mido.google.GoogleTasksSync
import app.mido.settings.AppSettings
import kotlinx.coroutines.launch

/** Connect Google Tasks: tasks made there show up in Mido, and finishing one in Mido finishes it in Google. */
@Composable
fun GoogleTasksSection() {
    val context = LocalContext.current
    val settings = remember { AppSettings(context) }
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(settings.googleTasksOn) }
    var needsSignIn by remember { mutableStateOf(settings.googleTasksNeedsSignIn) }
    var last by remember { mutableStateOf(settings.googleTasksLastSync) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun sync() {
        scope.launch {
            busy = true
            val outcome = GoogleTasksSync.run(context)
            busy = false
            needsSignIn = settings.googleTasksNeedsSignIn
            last = settings.googleTasksLastSync
            message = when (outcome) {
                is GoogleTasksSync.Outcome.Done ->
                    "Synced: ${outcome.imported} new, ${outcome.updated} changed, ${outcome.removed} removed, ${outcome.pushed} sent to Google."
                GoogleTasksSync.Outcome.NeedsSignIn -> "Google needs you to approve access again."
                GoogleTasksSync.Outcome.Off -> null
                is GoogleTasksSync.Outcome.Failed -> "Couldn't sync: ${outcome.message}"
            }
        }
    }

    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            settings.googleTasksOn = true
            on = true
            sync()
        } else {
            message = "Access wasn't approved."
        }
    }

    fun connect() {
        scope.launch {
            busy = true
            try {
                when (val r = GoogleAuth.authorize(context)) {
                    is GoogleAuth.Result.NeedsConsent -> consent.launch(IntentSenderRequest.Builder(r.pendingIntent).build())
                    is GoogleAuth.Result.Token -> {
                        settings.googleTasksOn = true
                        on = true
                        sync()
                    }
                }
            } catch (e: Exception) {
                message = "Couldn't connect: ${e.message ?: "unknown error"}"
            } finally {
                busy = false
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Google Tasks", style = MaterialTheme.typography.titleSmall)
        Text(
            "Tasks you make in Google Tasks (on your computer or phone) appear in Mido, as all-day tasks. " +
                "Finishing one in Mido finishes it in Google. Nothing from Mido is sent to Google except that.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!on) {
            Button(onClick = { connect() }, enabled = !busy) { Text("Connect Google Tasks") }
        } else {
            Text(
                if (last.isBlank()) "Connected. Not synced yet." else "Connected. Last synced $last.",
                style = MaterialTheme.typography.bodyMedium,
            )
            if (needsSignIn) {
                Button(onClick = { connect() }, enabled = !busy) { Text("Approve access again") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { sync() }, enabled = !busy) { Text(if (busy) "Syncing…" else "Sync now") }
                OutlinedButton(onClick = {
                    settings.googleTasksOn = false
                    on = false
                    message = "Disconnected. Tasks already imported stay in Mido."
                }) { Text("Disconnect") }
            }
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }

        // Google Cloud Console asks for this once, when you register Mido.
        var showSha by remember { mutableStateOf(false) }
        OutlinedButton(onClick = { showSha = !showSha }) { Text(if (showSha) "Hide app fingerprint" else "Show my app's SHA-1 (for setup)") }
        if (showSha) {
            val sha = remember { app.mido.google.SigningInfo.sha1(context) }
            val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
            if (sha == null) {
                Text("Couldn't read it.", style = MaterialTheme.typography.bodySmall)
            } else {
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(sha, style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedButton(onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(sha)) }) { Text("Copy") }
            }
        }
        Text(
            "Mido checks every 15 minutes or so, and when you press Sync now.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
