package com.nicolastorreio.logme.security

import android.content.Context
import com.nicolastorreio.logme.data.db.LogmeDatabase
import com.nicolastorreio.logme.di.DataContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface SessionState {
    /** First launch (or after a reset): no vault, no database. */
    data object NeedsSetup : SessionState

    data object Locked : SessionState

    /** The database is open; [data] gives the repositories. */
    data class Unlocked(val data: DataContainer) : SessionState
}

/**
 * Owns the locked / unlocked state. The database is only open, and its key only in memory, between
 * [unlock] and [lock]. Locks by itself once the app has been in the background for [LOCK_DELAY_MS].
 */
class SessionManager(
    private val context: Context,
    private val vault: KeyVault,
    private val onReset: () -> Unit = {},
    private val now: () -> Long = { android.os.SystemClock.elapsedRealtime() },
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow<SessionState>(if (vault.exists()) SessionState.Locked else SessionState.NeedsSetup)
    val state: StateFlow<SessionState> = _state.asStateFlow()

    private var lockJob: Job? = null
    private var backgroundSince: Long? = null

    /** Opens the database with the 32-byte key from the vault. The key array is wiped. */
    fun unlock(databaseKey: ByteArray) {
        val sqlcipherKey = SqlCipherKey.fromRawKey(databaseKey)
        databaseKey.fill(0)
        val database = LogmeDatabase.open(context, sqlcipherKey)
        _state.value = SessionState.Unlocked(DataContainer(database, sqlcipherKey))
    }

    fun lock() {
        val current = _state.value
        if (current is SessionState.Unlocked) {
            _state.value = SessionState.Locked
            current.data.close()
        }
    }

    /** Deletes the database, the vault and the Keystore key, then runs [onReset]. Everything recorded is lost. */
    fun reset() {
        lock()
        context.deleteDatabase(LogmeDatabase.FILE_NAME)
        vault.delete()
        BiometricKey.delete()
        onReset()
        _state.value = SessionState.NeedsSetup
    }

    fun onAppBackgrounded() {
        backgroundSince = now()
        lockJob = scope.launch {
            delay(LOCK_DELAY_MS)
            lock()
        }
    }

    fun onAppForegrounded() {
        lockJob?.cancel()
        // The timer doesn't run while Android has the process frozen: check the clock too.
        val since = backgroundSince
        if (since != null && now() - since >= LOCK_DELAY_MS) lock()
        backgroundSince = null
    }

    companion object {
        const val LOCK_DELAY_MS = 60_000L
    }
}
