package app.mido.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TriageTest {
    private val day = Triage.ASK_AFTER_MS
    private fun t(id: Long, created: Long = 0, due: Long? = null) = TaskEntity(id = id, title = "t$id", dueAt = due, createdAt = created)

    @Test fun justATitleIsUncategorized() = assertTrue(Triage.isUncategorized(t(1)))

    @Test fun anythingExtraCategorizes() {
        assertFalse(Triage.isUncategorized(t(1, due = 5)))
        assertFalse(Triage.isUncategorized(t(1).copy(repeatRule = "x")))
        assertFalse(Triage.isUncategorized(t(1).copy(locationName = "Home")))
        assertFalse(Triage.isUncategorized(t(1).copy(completed = true)))
        assertFalse(Triage.isUncategorized(t(1).copy(pinned = true)))
    }

    @Test fun splitPutsNewestLooseFirst() {
        val (loose, rest) = Triage.split(listOf(t(1, 10), t(2, due = 9), t(3, 30), t(4, 20)))
        assertEquals(listOf(3L, 4L, 1L), loose.map { it.id })
        assertEquals(listOf(2L), rest.map { it.id })
    }

    @Test fun asksAfterADay() {
        val x = t(1, created = 1000)
        assertFalse(Triage.shouldAsk(x, 1000 + day - 1))
        assertTrue(Triage.shouldAsk(x, 1000 + day))
    }

    @Test fun noStopsAskingAndSnoozeDelays() {
        val x = t(1, created = 0)
        assertFalse(Triage.shouldAsk(x.copy(triageDismissed = true), day * 5))
        assertFalse(Triage.shouldAsk(x.copy(triageSnoozedUntil = day * 3), day * 2))
        assertTrue(Triage.shouldAsk(x.copy(triageSnoozedUntil = day * 3), day * 3))
        assertFalse(Triage.shouldAsk(x.copy(dueAt = 1), day * 5))
    }

    @Test fun quietHours() {
        assertTrue(Triage.isQuietHour(3)); assertTrue(Triage.isQuietHour(22)); assertFalse(Triage.isQuietHour(8)); assertFalse(Triage.isQuietHour(21))
    }
}
