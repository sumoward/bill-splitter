package com.billsplitter.app.data

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class LocalWritesTest {
    @Test
    fun `queued write finishes when its caller is cancelled but skips UI feedback`() = runBlocking {
        val mutex = Mutex(locked = true)
        var stored = ""
        var notified = false
        val caller = launch(start = CoroutineStart.UNDISPATCHED) {
            mutex.completeLocalWrite { stored = "saved" }
            ensureActive()
            notified = true
        }
        caller.cancel()
        mutex.unlock()
        caller.join()
        assertEquals("saved", stored)
        assertFalse(notified)
    }
}
