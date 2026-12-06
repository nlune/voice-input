package org.futo.voiceinput.shared.ggml

import org.junit.Assert.*
import org.junit.Test

class InferenceResultTest {
    @Test fun distinguishesNativeFailureFromRecognizedPunctuation() {
        assertThrows(InferenceFailedException::class.java) { requireInferenceResult(null) }
        assertEquals("?", requireInferenceResult("?"))
        assertEquals("", requireInferenceResult(""))
    }
}
