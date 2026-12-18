package app.mido.suggest

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** A task a notification ("Fix") asked the app to open for editing. */
object PendingEdit {
    var taskId by mutableStateOf<Long?>(null)
}
