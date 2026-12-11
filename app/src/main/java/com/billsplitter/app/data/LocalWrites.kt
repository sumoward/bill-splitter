package com.billsplitter.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal suspend fun <T> Mutex.completeLocalWrite(write: () -> T): T =
    withContext(NonCancellable) {
        withLock { withContext(Dispatchers.IO) { write() } }
    }
