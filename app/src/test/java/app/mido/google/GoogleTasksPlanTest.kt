package app.mido.google

import app.mido.data.GoogleTasksPlan
import app.mido.data.RemoteTask
import app.mido.data.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GoogleTasksPlanTest {
    private fun remote(id: String, completed: Boolean = false, updated: String = "u1", list: String = "L") =
        RemoteTask(id, list, "Task $id", "", LocalDate.of(2026, 11, 25), completed, updated)

    private fun local(id: String, completed: Boolean = false, updated: String = "u1", dirty: Boolean = false, list: String = "L") =
        TaskEntity(id = id.hashCode().toLong(), title = "Task $id", googleTaskId = id, googleListId = list,
            googleUpdated = updated, googleDirty = dirty, completed = completed)

    private val lists = setOf("L")

    @Test fun newOpenTasksAreImportedButFinishedOnesAreNot() {
        val p = GoogleTasksPlan.plan(listOf(remote("a"), remote("b", completed = true)), emptyList(), lists, emptySet())
        assertEquals(listOf("a"), p.insert.map { it.id })
    }

    @Test fun tasksYouDeletedInMidoAreNotImportedAgain() {
        val p = GoogleTasksPlan.plan(listOf(remote("a")), emptyList(), lists, ignored = setOf("a"))
        assertTrue(p.insert.isEmpty())
    }

    @Test fun finishingInGoogleFinishesInMido() {
        val p = GoogleTasksPlan.plan(listOf(remote("a", completed = true, updated = "u2")), listOf(local("a")), lists, emptySet())
        assertEquals(1, p.update.size)
        assertTrue(p.update[0].second.completed)
    }

    @Test fun unchangedTasksAreLeftAlone() {
        val p = GoogleTasksPlan.plan(listOf(remote("a")), listOf(local("a")), lists, emptySet())
        assertTrue(p.insert.isEmpty() && p.update.isEmpty() && p.delete.isEmpty() && p.push.isEmpty())
    }

    @Test fun editsInGoogleUpdateTheMidoCopy() {
        val p = GoogleTasksPlan.plan(listOf(remote("a", updated = "u2")), listOf(local("a")), lists, emptySet())
        assertEquals(1, p.update.size)
    }

    @Test fun finishedInMidoIsPushedAndNotOverwrittenByGoogleMeanwhile() {
        // Mido finished it (dirty) but Google still shows it open: push, and don't reopen it locally.
        val p = GoogleTasksPlan.plan(listOf(remote("a")), listOf(local("a", completed = true, dirty = true)), lists, emptySet())
        assertEquals(1, p.push.size)
        assertTrue(p.update.isEmpty())
    }

    @Test fun deletedInGoogleIsRemovedFromMido() {
        val p = GoogleTasksPlan.plan(emptyList(), listOf(local("a")), lists, emptySet())
        assertEquals(1, p.delete.size)
    }

    @Test fun neverDeletesFromAListThatWasNotFetched() {
        val p = GoogleTasksPlan.plan(emptyList(), listOf(local("a", list = "OTHER")), lists, emptySet())
        assertTrue(p.delete.isEmpty())
    }

    @Test fun neverDeletesATaskWithUnpushedChanges() {
        val p = GoogleTasksPlan.plan(emptyList(), listOf(local("a", completed = true, dirty = true)), lists, emptySet())
        assertTrue(p.delete.isEmpty())
        assertEquals(1, p.push.size)
    }

    @Test fun localTasksWithoutAGoogleIdAreIgnored() {
        val p = GoogleTasksPlan.plan(listOf(remote("a")), listOf(TaskEntity(title = "mine")), lists, emptySet())
        assertEquals(1, p.insert.size)
        assertTrue(p.delete.isEmpty() && p.push.isEmpty())
    }
}
