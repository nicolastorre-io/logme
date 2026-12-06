package com.nicolastorreio.logme.ui.notebooks

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nicolastorreio.logme.R
import com.nicolastorreio.logme.ui.components.BackTopBar
import com.nicolastorreio.logme.ui.components.EmptyState
import com.nicolastorreio.logme.ui.components.ErrorText
import com.nicolastorreio.logme.ui.components.framed
import com.nicolastorreio.logme.ui.components.minutesToDisplayTime
import com.nicolastorreio.logme.ui.lock.authenticateWithBiometrics
import com.nicolastorreio.logme.ui.lock.lockErrorText
import com.nicolastorreio.logme.ui.sessionViewModel
import javax.crypto.Cipher

@Composable
fun NotebooksScreen(
    onBack: () -> Unit,
    onAddNotebook: () -> Unit,
    onEditNotebook: (Long) -> Unit,
    viewModel: NotebooksViewModel = sessionViewModel { data, app -> NotebooksViewModel(data.notebookRepository, app.vault) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { BackTopBar(stringResource(R.string.notebooks_title), onBack) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddNotebook, elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp)) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.notebook_create))
            }
        },
    ) { innerPadding ->
        val list = state.notebooks ?: return@Scaffold
        Column(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                if (list.isEmpty()) {
                    EmptyState(stringResource(R.string.notebooks_empty))
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 88.dp)) {
                        items(list, key = { it.id }) { notebook ->
                            val hidden = if (notebook.hidden) stringResource(R.string.notebook_hidden_mark) else null
                            val variables = pluralStringResource(R.plurals.notebook_variable_count, notebook.variableIds.size, notebook.variableIds.size)
                            val reminder = notebook.reminderMinutes?.let { stringResource(R.string.notebook_reminder_at, minutesToDisplayTime(it)) }
                            ListItem(
                                supportingContent = { Text(listOfNotNull(hidden, variables, reminder).joinToString(" · ")) },
                                modifier = Modifier.clickable { onEditNotebook(notebook.id) },
                            ) {
                                Text(notebook.name)
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
            // Always there, even with no notebook to list: it is the only way to the hidden ones.
            VersionLine(hiddenRevealed = state.hiddenRevealed, onTap = viewModel::onVersionTap)
        }
    }

    state.reveal?.let { reveal ->
        RevealDialog(
            reveal = reveal,
            onBegin = viewModel::beginReveal,
            onComplete = viewModel::completeReveal,
            onBiometricError = viewModel::onRevealBiometricError,
            onInputChange = viewModel::clearRevealError,
            onDismiss = viewModel::cancelReveal,
        )
    }
}

/** The app version. Nothing shows that it can be tapped. */
@Composable
private fun VersionLine(hiddenRevealed: Boolean, onTap: () -> Unit) {
    val context = LocalContext.current
    val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    Text(
        stringResource(if (hiddenRevealed) R.string.app_version_hidden_shown else R.string.app_version, version),
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onTap)
            .padding(16.dp),
    )
}

/** The passphrase, then the biometric prompt: the two factors of the unlock screen, asked again. */
@Composable
private fun RevealDialog(
    reveal: RevealUiState,
    onBegin: () -> Cipher?,
    onComplete: (String, Cipher) -> Unit,
    onBiometricError: (CharSequence?) -> Unit,
    onInputChange: () -> Unit,
    onDismiss: () -> Unit,
) {
    val activity = LocalActivity.current as FragmentActivity
    // Not saved across process death on purpose: a passphrase must not land in the saved instance state.
    val passphraseState = remember { TextFieldState() }
    val passphrase = passphraseState.text.toString()
    LaunchedEffect(passphrase) { onInputChange() }
    val promptTitle = stringResource(R.string.reveal_title)
    val cancelLabel = stringResource(R.string.action_cancel)

    fun submit() {
        val cipher = onBegin() ?: return
        val typed = passphrase
        activity.authenticateWithBiometrics(
            cipher = cipher,
            title = promptTitle,
            cancelLabel = cancelLabel,
            onSuccess = { authenticated -> onComplete(typed, authenticated) },
            onError = onBiometricError,
        )
    }

    AlertDialog(
        modifier = Modifier.framed(),
        onDismissRequest = onDismiss,
        title = { Text(promptTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.lock_unlock_intro))
                OutlinedSecureTextField(
                    state = passphraseState,
                    label = { Text(stringResource(R.string.lock_passphrase)) },
                    enabled = !reveal.busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                reveal.error?.let { ErrorText(lockErrorText(it)) }
            }
        },
        confirmButton = {
            TextButton(onClick = ::submit, enabled = passphrase.isNotEmpty() && !reveal.busy) {
                Text(stringResource(R.string.action_continue))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
