package com.nicolastorreio.logme.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nicolastorreio.logme.R
import com.nicolastorreio.logme.data.ThemeMode
import com.nicolastorreio.logme.domain.model.Notebook
import com.nicolastorreio.logme.ui.appContainer
import com.nicolastorreio.logme.ui.theme.Hairline

/** Top bar of the Log and Dashboard tabs: the current notebook, and the way to change it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotebookTopBar(
    notebooks: List<Notebook>,
    current: Notebook?,
    onSelect: (Long) -> Unit,
    onManageNotebooks: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    LogmeTopBar(
        title = {
            Box {
                TextButton(onClick = { expanded = true }, shape = MaterialTheme.shapes.small, contentPadding = PaddingValues(end = 4.dp)) {
                    Text(
                        current?.name ?: stringResource(R.string.notebook_none),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = stringResource(R.string.notebook_choose))
                }
                FramedMenu(expanded = expanded, onDismiss = { expanded = false }) {
                    for (notebook in notebooks) {
                        DropdownMenuItem(
                            text = { Text(notebook.name) },
                            onClick = {
                                expanded = false
                                onSelect(notebook.id)
                            },
                        )
                    }
                    if (notebooks.isNotEmpty()) HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.notebook_manage)) },
                        onClick = {
                            expanded = false
                            onManageNotebooks()
                        },
                    )
                }
            }
        },
        actions = { MainActions() },
    )
}

/** Top bar of a screen opened from another one. */
@Composable
fun BackTopBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    LogmeTopBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        },
        actions = actions,
    )
}

/** Every top bar: a title on the page, closed by a rule. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogmeTopBar(
    title: @Composable () -> Unit,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable () -> Unit = {},
) {
    Column {
        TopAppBar(title = title, navigationIcon = navigationIcon, actions = { actions() })
        HorizontalDivider()
    }
}

/** The actions of the three tabs: page setting and lock. */
@Composable
fun MainActions() {
    ThemeAction()
    LockAction()
}

/** Closes the database and goes back to the unlock screen. */
@Composable
fun LockAction() {
    val session = appContainer().session
    IconButton(onClick = session::lock) {
        Icon(Icons.Filled.Lock, contentDescription = stringResource(R.string.action_lock))
    }
}

/** Chooses the light page, the dark one, or the phone's setting. */
@Composable
fun ThemeAction() {
    val preferences = appContainer().preferences
    val current by preferences.themeMode.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(painterResource(R.drawable.ic_contrast), contentDescription = stringResource(R.string.action_theme))
        }
        FramedMenu(expanded = expanded, onDismiss = { expanded = false }) {
            for (mode in ThemeMode.entries) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                when (mode) {
                                    ThemeMode.SYSTEM -> R.string.theme_system
                                    ThemeMode.LIGHT -> R.string.theme_light
                                    ThemeMode.DARK -> R.string.theme_dark
                                },
                            ),
                        )
                    },
                    leadingIcon = {
                        if (mode == current) Icon(Icons.Filled.Check, contentDescription = null) else Spacer(Modifier.size(24.dp))
                    },
                    onClick = {
                        expanded = false
                        preferences.setThemeMode(mode)
                    },
                )
            }
        }
    }
}

/** A dropdown menu as a framed sheet of paper, without shadow. */
@Composable
fun FramedMenu(expanded: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shadowElevation = 0.dp,
        border = BorderStroke(Hairline, MaterialTheme.colorScheme.outline),
        content = content,
    )
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

/** A centered explanation with an optional action, for a screen that has nothing to show yet. */
@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier, action: @Composable () -> Unit = {}) {
    Box(modifier = modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            action()
        }
    }
}
