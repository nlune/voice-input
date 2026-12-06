package org.futo.voiceinput.bubble

import org.junit.Assert.*
import org.junit.Test

class DictationSessionTest {
    private val session = DictationSession<String>()
    private val commits = mutableListOf<String>()

    private fun start(): Long {
        session.observe("editor A")
        return session.start { commits.add(it) }!!
    }

    @Test fun commitsToCapturedConnectionOnlyOnce() {
        val id = start()
        session.complete(id, "hello")
        session.complete(id, "duplicate")
        assertEquals(listOf("hello"), commits)
        assertFalse(session.canCopy)
    }

    @Test fun switchingAwayAndBackRequiresExplicitCopy() {
        val id = start()
        assertTrue(session.observe("editor B"))
        session.observe("editor A")
        session.complete(id, "hello")
        assertTrue(commits.isEmpty())
        assertTrue(session.copyTo { assertEquals("hello", it) })
        assertTrue(session.copyTo { assertEquals("hello", it) })
    }

    @Test fun restartInvalidatesEvenWhenFieldLooksIdentical() {
        val id = start()
        session.observe(null)
        session.observe("editor A")
        session.complete(id, "hello")
        assertTrue(session.canCopy)
        assertTrue(commits.isEmpty())
    }

    @Test fun hiddenOrProtectedTargetsCannotStartOrCopy() {
        val id = start()
        session.observe(null)
        session.complete(id, "hello")
        assertFalse(session.canCopy)
        assertFalse(session.copyTo { fail("Unexpected clipboard write") })
        assertNull(session.start { commits.add(it) })
        session.observe("ordinary editor")
        assertTrue(session.canCopy)
        assertTrue(session.copyTo { assertEquals("hello", it) })
        assertTrue(commits.isEmpty())
    }

    @Test fun startingAgainDiscardsRecoveryAndIgnoresOldCallbacks() {
        val first = start()
        session.observe("editor B")
        session.complete(first, "old")
        val second = session.start { commits.add(it) }!!
        assertFalse(session.canCopy)
        session.complete(first, "late")
        session.complete(second, "new")
        assertEquals(listOf("new"), commits)
    }

    @Test fun discardingDropsLateResultsAndKeepsTheEditorReady() {
        val cancelled = start()
        session.discard(cancelled)
        session.complete(cancelled, "discarded")
        assertFalse(session.canCopy)
        assertTrue(commits.isEmpty())

        val next = session.start { commits.add(it) }!!
        session.discard(cancelled)
        session.complete(next, "next")
        assertEquals(listOf("next"), commits)
    }

    @Test fun discardingAfterTargetLossNeverOffersCopy() {
        val cancelled = start()
        session.observe("editor B")
        session.discard(cancelled)
        session.complete(cancelled, "discarded")
        assertFalse(session.canCopy)
        assertTrue(commits.isEmpty())
    }

    @Test fun failedClipboardWriteLeavesTranscriptAvailable() {
        val id = start()
        session.observe("editor B")
        session.complete(id, "hello")
        assertFalse(session.copyTo { throw SecurityException() })
        assertTrue(session.canCopy)
        assertTrue(session.copyTo { assertEquals("hello", it) })
        assertTrue(session.canCopy)
    }

    @Test fun shutdownDiscardsPendingAndLateResults() {
        val first = start()
        session.clear()
        session.complete(first, "late")
        session.observe("editor A")
        assertFalse(session.canCopy)
        assertTrue(commits.isEmpty())
    }
}
