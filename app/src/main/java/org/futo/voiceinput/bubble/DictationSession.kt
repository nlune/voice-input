package org.futo.voiceinput.bubble

/** Main-thread state. An observed break in eligibility permanently unbinds that recording. */
internal class DictationSession<T : Any> {
    private var target: T? = null
    private var nextId = 0L
    private var activeId: Long? = null
    private var commit: ((String) -> Unit)? = null
    private var pending: String? = null

    val hasPendingTranscript get() = pending != null
    val canCopy get() = target != null && pending != null

    /** Returns true once when a recording loses its original target. */
    fun observe(current: T?): Boolean {
        if (target == current) return false
        target = current
        val lost = commit != null
        commit = null
        return lost
    }

    fun start(insert: (String) -> Unit): Long? {
        if (target == null || activeId != null) return null
        pending = null
        commit = insert
        return (++nextId).also { activeId = it }
    }

    fun discard(id: Long) {
        if (activeId != id) return
        activeId = null
        commit = null
    }

    fun complete(id: Long, text: String) {
        if (activeId != id) return
        val original = commit
        activeId = null
        commit = null
        if (text.isBlank()) return
        if (original == null) {
            pending = text
        } else {
            try {
                original(text)
            } catch (_: RuntimeException) {
                pending = text
            }
        }
    }

    fun copyTo(write: (String) -> Unit): Boolean {
        val text = pending ?: return false
        if (target == null) return false
        try {
            write(text)
        } catch (_: SecurityException) {
            return false
        }
        // Android can silently reject a clipboard write. Keep explicit re-copy
        // available until the next recording or service shutdown.
        return true
    }

    fun clear() {
        activeId = null
        observe(null)
        commit = null
        pending = null
    }
}
