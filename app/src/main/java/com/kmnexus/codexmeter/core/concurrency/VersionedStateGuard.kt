package com.kmnexus.codexmeter.core.concurrency

import com.kmnexus.codexmeter.domain.model.LocalAccountId
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class SnapshotEpoch(
    val accountId: LocalAccountId,
    val generation: Long,
)

class VersionedStateGuard {

    private data class GuardState(
        val generation: Long = 0L,
        val inFlightEdits: Int = 0,
    )

    private val guardState = AtomicReference(GuardState())
    private val discardedWriteCounter = AtomicInteger(0)
    private val committedWriteCounter = AtomicInteger(0)
    private val commitMutex = Mutex()

    val discardedWrites: Int
        get() = discardedWriteCounter.get()

    val committedWrites: Int
        get() = committedWriteCounter.get()

    val inFlightEdits: Int
        get() = guardState.get().inFlightEdits

    val generation: Long
        get() = guardState.get().generation

    fun captureReadToken(accountId: LocalAccountId): SnapshotEpoch =
        SnapshotEpoch(accountId = accountId, generation = guardState.get().generation)

    fun beginEdit() {
        while (true) {
            val current = guardState.get()
            val next = GuardState(
                generation = current.generation + 1L,
                inFlightEdits = current.inFlightEdits + 1,
            )
            if (guardState.compareAndSet(current, next)) return
        }
    }

    fun endEdit() {
        while (true) {
            val current = guardState.get()
            check(current.inFlightEdits > 0) {
                "VersionedStateGuard.endEdit() called without a matching beginEdit()"
            }
            val next = GuardState(
                generation = current.generation + 1L,
                inFlightEdits = current.inFlightEdits - 1,
            )
            if (guardState.compareAndSet(current, next)) return
        }
    }

    fun isFresh(epoch: SnapshotEpoch, selectedAccountId: LocalAccountId?): Boolean {
        val current = guardState.get()
        return current.generation == epoch.generation &&
            current.inFlightEdits == 0 &&
            epoch.accountId == selectedAccountId
    }

    suspend fun commitIfFresh(
        epoch: SnapshotEpoch,
        selectedAccountIdProvider: suspend () -> LocalAccountId?,
        write: suspend () -> Unit,
    ): Boolean = commitMutex.withLock {
        val selectedAccountId = selectedAccountIdProvider()
        if (isFresh(epoch, selectedAccountId)) {
            write()
            committedWriteCounter.incrementAndGet()
            true
        } else {
            discardedWriteCounter.incrementAndGet()
            false
        }
    }

    suspend fun commitIfFresh(
        epoch: SnapshotEpoch,
        selectedAccountId: LocalAccountId?,
        write: suspend () -> Unit,
    ): Boolean = commitIfFresh(
        epoch = epoch,
        selectedAccountIdProvider = { selectedAccountId },
        write = write,
    )

    suspend fun commitSerialized(write: suspend () -> Unit) {
        commitMutex.withLock {
            write()
            committedWriteCounter.incrementAndGet()
        }
    }
}
