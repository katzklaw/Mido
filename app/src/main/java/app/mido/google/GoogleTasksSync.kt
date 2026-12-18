package app.mido.google

import android.content.Context
import app.mido.data.AppDatabase
import app.mido.data.GoogleTasksPlan
import app.mido.data.RemoteTask
import app.mido.data.TaskEntity
import app.mido.reminders.Reminders
import app.mido.settings.AppSettings
import app.mido.widget.WidgetUpdater
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Google Tasks → Mido, and "done" back to Google. See [GoogleTasksPlan] for the rules. */
object GoogleTasksSync {
    sealed interface Outcome {
        data class Done(val imported: Int, val updated: Int, val removed: Int, val pushed: Int) : Outcome
        data object NeedsSignIn : Outcome
        data object Off : Outcome
        data class Failed(val message: String) : Outcome
    }

    /**
     * Runs off the main thread. The Sync now button calls this from the screen, and network calls on the main thread
     * are not allowed, which is why the button reported a failure while the background sync worked.
     */
    suspend fun run(context: Context): Outcome = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runSync(context) }

    private suspend fun runSync(context: Context): Outcome {
        val app = context.applicationContext
        val settings = AppSettings(app)
        if (!settings.googleTasksOn) return Outcome.Off

        val token = try {
            when (val r = GoogleAuth.authorize(app)) {
                is GoogleAuth.Result.Token -> r.value
                is GoogleAuth.Result.NeedsConsent -> {
                    settings.googleTasksNeedsSignIn = true
                    return Outcome.NeedsSignIn
                }
            }
        } catch (e: Exception) {
            return Outcome.Failed(describe(e))
        }
        settings.googleTasksNeedsSignIn = false

        return try {
            val api = GoogleTasksApi(token)
            val dao = AppDatabase.get(app).taskDao()
            val reminders = Reminders.gateway(app)
            val zone = ZoneId.systemDefault()

            // 1. Tell Google about anything finished or reopened here, before looking at what Google says.
            var pushed = 0
            for (t in dao.getGoogleMirrored().filter { it.googleDirty }) {
                val listId = t.googleListId ?: continue
                val id = t.googleTaskId ?: continue
                api.setCompleted(listId, id, t.completed)
                dao.update(t.copy(googleDirty = false))
                pushed++
            }

            // 2. Read Google's lists and work out what changed.
            val lists = api.lists()
            val remote = lists.flatMap { api.tasks(it.id) }
            val plan = GoogleTasksPlan.plan(remote, dao.getGoogleMirrored(), lists.map { it.id }.toSet(), settings.googleIgnored)

            for (r in plan.insert) {
                val entity = TaskEntity(
                    title = r.title, notes = r.notes,
                    dueAt = r.dueDate?.atStartOfDay(zone)?.toInstant()?.toEpochMilli(),
                    allDay = r.dueDate != null,
                    googleTaskId = r.id, googleListId = r.listId, googleUpdated = r.updated,
                )
                val id = dao.insert(entity)
                runCatching { reminders.schedule(entity.copy(id = id)) }
            }
            for ((local, r) in plan.update) {
                val updated = merge(local, r, zone)
                dao.update(updated)
                runCatching { if (updated.completed) reminders.cancel(updated.id) else reminders.schedule(updated) }
            }
            for (t in plan.delete) {
                dao.delete(t)
                runCatching { reminders.cancel(t.id) }
            }

            settings.googleTasksLastSync = LocalDateTime.now().format(DateTimeFormatter.ofPattern("MMM d, h:mm a"))
            WidgetUpdater.refresh(app)
            Outcome.Done(plan.insert.size, plan.update.size, plan.delete.size, pushed)
        } catch (e: GoogleTasksApi.AuthExpired) {
            settings.googleTasksNeedsSignIn = true
            Outcome.NeedsSignIn
        } catch (e: Exception) {
            Outcome.Failed(describe(e))
        }
    }

    private fun describe(e: Exception): String = e.message?.takeIf { it.isNotBlank() } ?: e.javaClass.simpleName

    /** Applies Google's version of a task to the Mido copy. */
    private fun merge(local: TaskEntity, r: RemoteTask, zone: ZoneId): TaskEntity {
        val due = r.dueDate?.atStartOfDay(zone)?.toInstant()?.toEpochMilli()
        val completedNow = r.completed && !local.completed
        return local.copy(
            title = r.title.ifBlank { local.title },
            notes = r.notes,
            dueAt = due,
            allDay = due != null,
            completed = r.completed,
            completedAt = when {
                !r.completed -> null
                completedNow -> System.currentTimeMillis()
                else -> local.completedAt
            },
            snoozedUntil = null,
            googleUpdated = r.updated,
        )
    }
}
