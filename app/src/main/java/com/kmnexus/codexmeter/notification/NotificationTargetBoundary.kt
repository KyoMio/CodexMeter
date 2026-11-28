package com.kmnexus.codexmeter.notification

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

// Lock order: VersionedStateGuard.commitMutex -> NotificationTargetBoundary (ADR-0002)
class NotificationTargetBoundary {
    private val mutex = Mutex()

    suspend fun <T> serialize(block: suspend () -> T): T = mutex.withLock { block() }
}
