package com.nicolastorreio.logme.ui.notebooks

import android.os.SystemClock
import android.security.keystore.KeyPermanentlyInvalidatedException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nicolastorreio.logme.data.repository.NotebookRepository
import com.nicolastorreio.logme.domain.model.Notebook
import com.nicolastorreio.logme.security.BiometricKey
import com.nicolastorreio.logme.security.KeyUnavailableException
import com.nicolastorreio.logme.security.KeyVault
import com.nicolastorreio.logme.security.WrongPassphraseException
import com.nicolastorreio.logme.ui.lock.LockError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.crypto.Cipher

/** The passphrase + biometric check asked before the hidden notebooks are shown. */
data class RevealUiState(val busy: Boolean = false, val error: LockError? = null)

data class NotebooksUiState(
    /** Null while loading. Without the hidden notebooks unless [hiddenRevealed]. */
    val notebooks: List<Notebook>? = null,
    val hiddenRevealed: Boolean = false,
    /** Not null while the check is on screen. */
    val reveal: RevealUiState? = null,
)

/**
 * The list of notebooks, and the way to the hidden ones: [REQUIRED_TAPS] quick taps on the version
 * line, then the passphrase and biometrics, exactly as at unlock. The same taps hide them again.
 */
class NotebooksViewModel(
    private val notebookRepository: NotebookRepository,
    private val vault: KeyVault,
    private val now: () -> Long = SystemClock::elapsedRealtime,
) : ViewModel() {
    private val reveal = MutableStateFlow<RevealUiState?>(null)
    private val taps = TapCounter(REQUIRED_TAPS, TAP_WINDOW_MS)

    val uiState: StateFlow<NotebooksUiState> =
        combine(notebookRepository.observeNotebooks(), notebookRepository.hiddenRevealed, reveal) { notebooks, revealed, reveal ->
            NotebooksUiState(notebooks, revealed, reveal)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotebooksUiState())

    fun onVersionTap() {
        if (!taps.tap(now())) return
        if (notebookRepository.hiddenRevealed.value) notebookRepository.concealHidden() else reveal.value = RevealUiState()
    }

    fun cancelReveal() {
        reveal.value = null
    }

    fun clearRevealError() {
        reveal.value = reveal.value?.copy(error = null)
    }

    /** The Keystore cipher to authenticate with the biometric prompt, null (with an error shown) when there is none. */
    fun beginReveal(): Cipher? = try {
        reveal.value = RevealUiState()
        BiometricKey.decryptCipher(vault.keystoreIv())
    } catch (e: KeyPermanentlyInvalidatedException) {
        reveal.value = RevealUiState(error = LockError.KeyLost)
        null
    } catch (e: KeyUnavailableException) {
        reveal.value = RevealUiState(error = LockError.KeyLost)
        null
    } catch (e: Exception) {
        reveal.value = RevealUiState(error = LockError.Unexpected)
        null
    }

    /** Opening the vault proves both factors; the key it gives is not needed here and is wiped at once. */
    fun completeReveal(passphrase: String, authenticated: Cipher) {
        reveal.value = RevealUiState(busy = true)
        viewModelScope.launch {
            val error = try {
                withContext(Dispatchers.Default) { vault.open(passphrase.toCharArray(), authenticated).fill(0) }
                null
            } catch (e: WrongPassphraseException) {
                LockError.WrongPassphrase
            } catch (e: Exception) {
                LockError.Unexpected
            }
            // Cancelled while the passphrase was being checked: nothing is shown.
            if (reveal.value == null) return@launch
            if (error == null) {
                notebookRepository.revealHidden()
                reveal.value = null
            } else {
                reveal.value = RevealUiState(error = error)
            }
        }
    }

    fun onRevealBiometricError(message: CharSequence?) {
        reveal.value = RevealUiState(error = message?.let { LockError.Biometric(it.toString()) })
    }

    companion object {
        const val REQUIRED_TAPS = 7
        const val TAP_WINDOW_MS = 2_000L
    }
}
