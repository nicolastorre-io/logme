package com.nicolastorreio.logme.ui.lock

import android.security.keystore.KeyPermanentlyInvalidatedException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nicolastorreio.logme.LogmeApp
import com.nicolastorreio.logme.security.BiometricKey
import com.nicolastorreio.logme.security.KeyUnavailableException
import com.nicolastorreio.logme.security.KeyVault
import com.nicolastorreio.logme.security.SessionManager
import com.nicolastorreio.logme.security.WrongPassphraseException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.crypto.Cipher

sealed interface LockError {
    data object PassphraseTooShort : LockError
    data object PassphrasesDiffer : LockError
    data object WrongPassphrase : LockError

    /** Android dropped the Keystore key: the data can't be decrypted any more, only a reset is possible. */
    data object KeyLost : LockError

    /** [message] comes from the system biometric prompt. */
    data class Biometric(val message: String) : LockError
    data object Unexpected : LockError
}

data class LockUiState(val busy: Boolean = false, val error: LockError? = null)

/**
 * Setup (first launch) and unlock. Both go in two moves because the biometric prompt belongs to the
 * activity: `begin…` returns the Keystore cipher to authenticate, `complete…` uses it once authenticated.
 */
class LockViewModel(
    private val vault: KeyVault,
    private val session: SessionManager,
) : ViewModel() {
    private val _uiState = MutableStateFlow(LockUiState())
    val uiState: StateFlow<LockUiState> = _uiState.asStateFlow()

    fun beginSetup(passphrase: String, confirmation: String): Cipher? {
        val error = when {
            passphrase.length < MIN_PASSPHRASE_LENGTH -> LockError.PassphraseTooShort
            passphrase != confirmation -> LockError.PassphrasesDiffer
            else -> null
        }
        if (error != null) {
            _uiState.value = LockUiState(error = error)
            return null
        }
        return keystoreCipher {
            BiometricKey.create()
            BiometricKey.encryptCipher()
        }
    }

    fun completeSetup(passphrase: String, authenticated: Cipher) = runBusy {
        session.unlockOnMain(vault.create(passphrase.toCharArray(), authenticated))
    }

    fun beginUnlock(): Cipher? = keystoreCipher { BiometricKey.decryptCipher(vault.keystoreIv()) }

    fun completeUnlock(passphrase: String, authenticated: Cipher) = runBusy {
        session.unlockOnMain(vault.open(passphrase.toCharArray(), authenticated))
    }

    fun onBiometricError(message: CharSequence?) {
        _uiState.value = LockUiState(error = message?.let { LockError.Biometric(it.toString()) })
    }

    fun clearError() = _uiState.update { it.copy(error = null) }

    /** Erases everything and goes back to the setup screen. */
    fun reset() {
        session.reset()
        _uiState.value = LockUiState()
    }

    private fun keystoreCipher(create: () -> Cipher): Cipher? = try {
        _uiState.value = LockUiState()
        create()
    } catch (e: KeyPermanentlyInvalidatedException) {
        _uiState.value = LockUiState(error = LockError.KeyLost)
        null
    } catch (e: KeyUnavailableException) {
        _uiState.value = LockUiState(error = LockError.KeyLost)
        null
    } catch (e: Exception) {
        _uiState.value = LockUiState(error = LockError.Unexpected)
        null
    }

    /** Key derivation takes a moment: off the main thread, with the screen showing progress. */
    private fun runBusy(block: suspend () -> Unit) {
        _uiState.value = LockUiState(busy = true)
        viewModelScope.launch {
            val error = try {
                withContext(Dispatchers.Default) { block() }
                null
            } catch (e: WrongPassphraseException) {
                LockError.WrongPassphrase
            } catch (e: Exception) {
                LockError.Unexpected
            }
            _uiState.value = LockUiState(error = error)
        }
    }

    private suspend fun SessionManager.unlockOnMain(databaseKey: ByteArray) =
        withContext(Dispatchers.Main) { unlock(databaseKey) }

    companion object {
        const val MIN_PASSPHRASE_LENGTH = 8

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as LogmeApp).container
                LockViewModel(container.vault, container.session)
            }
        }
    }
}
