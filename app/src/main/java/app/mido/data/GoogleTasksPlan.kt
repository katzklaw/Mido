package app.mido.data

import java.time.LocalDate

/** A task as Google Tasks reports it. [dueDate] is date-only, because Google Tasks has no time of day. */
data class RemoteTask(
    val id: String,
    val listId: String,
    val title: String,
    val notes: String,
    val dueDate: LocalDate?,
    val completed: Boolean,
    val updated: String,
)

/** What a sync should do. Pure data, so the rules can be tested without a phone or a network. */
data class GooglePlan(
    val insert: List<RemoteTask>,
    val update: List<Pair<TaskEntity, RemoteTask>>,
    val delete: List<TaskEntity>,
    /** Tasks finished or reopened in Mido that Google doesn't know about yet. */
    val push: List<TaskEntity>,
)

/**
 * Google Tasks → Mido, plus "done" going back. Rules:
 *  - open Google tasks you don't have yet are imported (finished ones aren't);
 *  - a task finished in Google gets finished in Mido, and a task that changed there is updated here;
 *  - a task deleted in Google is removed from Mido;
 *  - a task finished or reopened in Mido is pushed to Google first, and wins until it has been pushed;
 *  - a task you deleted in Mido ([ignored]) is not imported again.
 */
object GoogleTasksPlan {
    fun plan(remote: List<RemoteTask>, local: List<TaskEntity>, fetchedLists: Set<String>, ignored: Set<String>): GooglePlan {
        val mapped = local.filter { it.googleTaskId != null }
        val localIds = mapped.mapNotNull { it.googleTaskId }.toSet()
        val remoteById = remote.associateBy { it.id }

        val push = mapped.filter { it.googleDirty }
        val settled = mapped.filter { !it.googleDirty }

        val insert = remote.filter { !it.completed && it.id !in localIds && it.id !in ignored && it.title.isNotBlank() }

        val update = settled.mapNotNull { t ->
            val r = remoteById[t.googleTaskId] ?: return@mapNotNull null
            if (r.completed != t.completed || r.updated != t.googleUpdated) t to r else null
        }

        val delete = settled.filter { it.googleListId in fetchedLists && it.googleTaskId !in remoteById }
        return GooglePlan(insert, update, delete, push)
    }
}
