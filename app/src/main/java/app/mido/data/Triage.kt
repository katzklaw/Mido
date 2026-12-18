package app.mido.data

/** Sorting out "just a title" tasks from ones that have been given a date, place or repeat. */
object Triage {
    const val ASK_AFTER_MS = 24L * 60 * 60 * 1000

    /** Just a title: no date or time, no place, no repeat. Finished, pinned and shade-pinned tasks don't count. */
    fun isUncategorized(t: TaskEntity): Boolean =
        !t.completed && t.dueAt == null && t.repeatRule == null &&
            t.locationName.isNullOrBlank() && t.latitude == null && t.longitude == null &&
            !t.pinned && !t.shadePinned

    /** Uncategorized tasks (newest first), then everything else in its existing order. */
    fun split(tasks: List<TaskEntity>): Pair<List<TaskEntity>, List<TaskEntity>> {
        val (loose, sorted) = tasks.partition { isUncategorized(it) }
        return loose.sortedWith(compareByDescending<TaskEntity> { it.createdAt }.thenByDescending { it.id }) to sorted
    }

    /** True when it's time to ask "did you forget to categorize this?". */
    fun shouldAsk(t: TaskEntity, nowMs: Long): Boolean =
        isUncategorized(t) && !t.triageDismissed && nowMs >= (t.triageSnoozedUntil ?: (t.createdAt + ASK_AFTER_MS))

    /** Quiet hours: no nagging overnight. */
    fun isQuietHour(hour: Int): Boolean = hour < 8 || hour >= 22
}
