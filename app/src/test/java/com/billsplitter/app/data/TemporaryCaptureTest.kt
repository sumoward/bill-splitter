package com.billsplitter.app.data

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TemporaryCaptureTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun `cancelled scan deletes the captured file`() = runBlocking {
        val file = temporaryFolder.newFile("capture.jpg")
        val caller = launch(start = CoroutineStart.UNDISPATCHED) {
            file.useTemporaryCapture { awaitCancellation() }
        }
        caller.cancelAndJoin()
        assertFalse(file.exists())
    }
}
