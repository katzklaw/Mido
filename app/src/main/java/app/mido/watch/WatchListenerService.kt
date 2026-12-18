package app.mido.watch

import android.content.Context
import app.mido.data.toEntity
import app.mido.parser.QuickAddParser
import app.mido.reminders.Reminders
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.google.android.gms.wearable.WearableListenerService
import kotlinx.coroutines.runBlocking
import java.time.LocalDateTime

/** Receives tasks spoken into the watch app and adds them like any other quick-add. */
class WatchListenerService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        // The buffer is only valid during this call, so copy out what we need first.
        val incoming = events
            .filter { it.type == DataEvent.TYPE_CHANGED && it.dataItem.uri.path?.startsWith(PATH) == true }
            .map { Triple(it.dataItem.uri, it.dataItem.uri.path.orEmpty(), DataMapItem.fromDataItem(it.dataItem).dataMap.getString("text").orEmpty()) }
        for ((uri, path, text) in incoming) {
            if (text.isNotBlank() && firstTime(this, path)) {
                runBlocking {
                    val parsed = QuickAddParser.parse(text.trim(), LocalDateTime.now())
                    Reminders.repository(applicationContext).add(parsed.toEntity())
                }
            }
            Wearable.getDataClient(this).deleteDataItems(uri)
        }
    }

    companion object {
        const val PATH = "/mido/task/"
        private const val PREFS = "watch_inbox"

        /** Guards against the same watch message arriving twice. */
        private fun firstTime(context: Context, key: String): Boolean {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val seen = prefs.getStringSet("seen", emptySet()).orEmpty()
            if (key in seen) return false
            prefs.edit().putStringSet("seen", (seen + key).toList().takeLast(50).toSet()).apply()
            return true
        }
    }
}
