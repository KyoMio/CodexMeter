package com.kmnexus.codexmeter.app

import com.kmnexus.codexmeter.core.concurrency.VersionedStateGuard
import com.kmnexus.codexmeter.data.local.db.CodexMeterDatabase
import com.kmnexus.codexmeter.data.preferences.CurrentAccountStore
import com.kmnexus.codexmeter.data.secure.SecureSessionStore
import com.kmnexus.codexmeter.domain.account.DeletedAccountStateCleaner
import com.kmnexus.codexmeter.domain.settings.NotificationPreferenceStore
import java.time.Clock

class DebugFixtureBridge internal constructor(
    val database: CodexMeterDatabase,
    val sessionStore: SecureSessionStore,
    val currentAccountStore: CurrentAccountStore,
    val clock: Clock,
    val stateGuard: VersionedStateGuard,
    val deletedAccountStateCleaner: DeletedAccountStateCleaner? = null,
    val notificationPreferenceStore: NotificationPreferenceStore? = null,
    val republishCurrentState: (suspend () -> Unit)? = null,
)
