package com.nicolastorreio.logme.ui.lock

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nicolastorreio.logme.R
import com.nicolastorreio.logme.ui.components.ErrorText
import com.nicolastorreio.logme.ui.components.PrimaryButton
import com.nicolastorreio.logme.ui.components.ThemeAction
import com.nicolastorreio.logme.ui.components.framed

/** First-launch setup ([setup] = true: choose the passphrase) or unlock. Both end with the biometric prompt. */
@Composable
fun LockScreen(setup: Boolean, viewModel: LockViewModel = viewModel(factory = LockViewModel.Factory)) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalActivity.current as FragmentActivity

    // Not saved across process death on purpose: a passphrase must not land in the saved instance state.
    val passphraseState = remember(setup) { TextFieldState() }
    val confirmationState = remember(setup) { TextFieldState() }
    val passphrase = passphraseState.text.toString()
    val confirmation = confirmationState.text.toString()
    LaunchedEffect(passphrase, confirmation) { viewModel.clearError() }
    var confirmReset by remember { mutableStateOf(false) }
    var biometricsReady by remember { mutableStateOf(activity.canUseStrongBiometrics()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { biometricsReady = activity.canUseStrongBiometrics() }

    val promptTitle = stringResource(if (setup) R.string.lock_biometric_title_setup else R.string.lock_biometric_title_unlock)
    val cancelLabel = stringResource(R.string.action_cancel)

    fun submit() {
        val cipher = if (setup) viewModel.beginSetup(passphrase, confirmation) else viewModel.beginUnlock()
        if (cipher == null) return
        val typed = passphrase
        activity.authenticateWithBiometrics(
            cipher = cipher,
            title = promptTitle,
            cancelLabel = cancelLabel,
            onSuccess = { authenticated ->
                if (setup) viewModel.completeSetup(typed, authenticated) else viewModel.completeUnlock(typed, authenticated)
            },
            onError = viewModel::onBiometricError,
        )
    }

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            // The masthead: the name over a heavy rule.
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displayMedium)
            Box(Modifier.width(56.dp).height(6.dp).background(MaterialTheme.colorScheme.onSurface))
            Text(
                stringResource(if (setup) R.string.lock_setup_intro else R.string.lock_unlock_intro),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.widthIn(max = 480.dp).padding(top = 8.dp),
            )

            PassphraseField(passphraseState, stringResource(R.string.lock_passphrase), enabled = !state.busy)
            if (setup) {
                PassphraseField(confirmationState, stringResource(R.string.lock_passphrase_confirm), enabled = !state.busy)
                Text(
                    stringResource(R.string.lock_setup_warning),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.widthIn(max = 480.dp),
                )
            }

            state.error?.let { error ->
                ErrorText(lockErrorText(error))
            }
            if (!biometricsReady) {
                ErrorText(stringResource(R.string.lock_biometrics_missing), modifier = Modifier.widthIn(max = 480.dp))
            }

            if (state.busy) {
                CircularProgressIndicator()
            } else {
                PrimaryButton(
                    text = stringResource(if (setup) R.string.lock_action_create else R.string.lock_action_unlock),
                    onClick = ::submit,
                    enabled = biometricsReady && passphrase.isNotEmpty() && state.error != LockError.KeyLost,
                    modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp),
                )
                // Only once the data is unreadable anyway: nobody holding the locked phone can erase a readable logbook.
                if (!setup && state.error == LockError.KeyLost) {
                    TextButton(onClick = { confirmReset = true }, shape = MaterialTheme.shapes.small) {
                        Text(stringResource(R.string.lock_action_reset))
                    }
                }
            }
        }
        Box(modifier = Modifier.padding(innerPadding).padding(4.dp).fillMaxWidth(), contentAlignment = Alignment.TopEnd) {
            ThemeAction()
        }
    }

    if (confirmReset) {
        AlertDialog(
            modifier = Modifier.framed(),
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.lock_reset_title)) },
            text = { Text(stringResource(R.string.lock_reset_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmReset = false
                        viewModel.reset()
                    },
                ) {
                    Text(stringResource(R.string.lock_reset_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun PassphraseField(state: TextFieldState, label: String, enabled: Boolean) {
    OutlinedSecureTextField(
        state = state,
        label = { Text(label) },
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 480.dp),
    )
}

/** Also the errors of the same check asked again for the hidden notebooks. */
@Composable
internal fun lockErrorText(error: LockError): String = when (error) {
    LockError.PassphraseTooShort -> stringResource(R.string.lock_error_too_short, LockViewModel.MIN_PASSPHRASE_LENGTH)
    LockError.PassphrasesDiffer -> stringResource(R.string.lock_error_differ)
    LockError.WrongPassphrase -> stringResource(R.string.lock_error_wrong_passphrase)
    LockError.KeyLost -> stringResource(R.string.lock_error_key_lost)
    is LockError.Biometric -> error.message
    LockError.Unexpected -> stringResource(R.string.error_unexpected)
}
