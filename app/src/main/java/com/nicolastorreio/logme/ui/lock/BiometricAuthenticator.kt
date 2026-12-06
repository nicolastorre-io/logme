package com.nicolastorreio.logme.ui.lock

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import javax.crypto.Cipher

fun FragmentActivity.canUseStrongBiometrics(): Boolean =
    BiometricManager.from(this).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
        BiometricManager.BIOMETRIC_SUCCESS

/**
 * Shows the system biometric prompt for [cipher] (a Keystore cipher that only works once authenticated).
 * [onError] gets the system's message, or null when the user just cancelled.
 */
fun FragmentActivity.authenticateWithBiometrics(
    cipher: Cipher,
    title: String,
    cancelLabel: String,
    onSuccess: (Cipher) -> Unit,
    onError: (CharSequence?) -> Unit,
) {
    val callback = object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            val authenticated = result.cryptoObject?.cipher
            if (authenticated != null) onSuccess(authenticated) else onError(null)
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            val cancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                errorCode == BiometricPrompt.ERROR_CANCELED
            onError(if (cancelled) null else errString)
        }
    }
    val promptInfo = BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setNegativeButtonText(cancelLabel)
        .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
        .build()
    BiometricPrompt(this, ContextCompat.getMainExecutor(this), callback)
        .authenticate(promptInfo, BiometricPrompt.CryptoObject(cipher))
}
