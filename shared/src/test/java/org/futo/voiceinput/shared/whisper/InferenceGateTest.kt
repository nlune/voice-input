package org.futo.voiceinput.shared.whisper

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test

class InferenceGateTest {
    @Test fun cancellingAnOldOwnerCannotInterruptTheNextInference() = runBlocking {
        var interrupts = 0
        val gate = InferenceGate { interrupts++ }
        val first = Any()
        val second = Any()
        val started = CompletableDeferred<Unit>()
        val unwound = CompletableDeferred<Unit>()
        val nextStarted = CompletableDeferred<Unit>()
        val job = launch {
            gate.run(first) {
                started.complete(Unit)
                try {
                    awaitCancellation()
                } finally {
                    withContext(NonCancellable) { unwound.await() }
                }
            }
        }
        started.await()
        job.cancel()
        assertFalse(job.isActive)
        val next = launch {
            gate.run(second) {
                nextStarted.complete(Unit)
                awaitCancellation()
            }
        }
        gate.cancel(first)
        assertEquals(1, interrupts)
        unwound.complete(Unit)
        nextStarted.await()
        gate.cancel(first)
        assertEquals(1, interrupts)
        gate.cancel(second)
        assertEquals(2, interrupts)
        next.cancelAndJoin()
    }
}
