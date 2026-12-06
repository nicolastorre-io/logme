package com.nicolastorreio.logme.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.nicolastorreio.logme.LogmeApp
import com.nicolastorreio.logme.di.AppContainer
import com.nicolastorreio.logme.di.DataContainer
import com.nicolastorreio.logme.security.SessionState
import com.nicolastorreio.logme.ui.lock.LockScreen
import com.nicolastorreio.logme.ui.navigation.LogmeNavHost

/** The repositories of the unlocked session. Only provided under [LogmeRoot]'s unlocked branch. */
val LocalDataContainer = staticCompositionLocalOf<DataContainer> { error("the app is locked") }

@Composable
fun appContainer(): AppContainer = (LocalContext.current.applicationContext as LogmeApp).container

/** Lock screen or the app, following the session state. */
@Composable
fun LogmeRoot() {
    val session = appContainer().session
    val state by session.state.collectAsStateWithLifecycle()
    val sessionViewModels: SessionViewModelStore = viewModel()

    when (val current = state) {
        SessionState.NeedsSetup, SessionState.Locked -> {
            // Drops every screen ViewModel of the session that just ended, and the values they hold.
            LaunchedEffect(current) { sessionViewModels.reset() }
            LockScreen(setup = current == SessionState.NeedsSetup)
        }

        is SessionState.Unlocked -> key(current.data) {
            CompositionLocalProvider(
                LocalDataContainer provides current.data,
                LocalViewModelStoreOwner provides sessionViewModels,
            ) {
                LogmeNavHost()
            }
        }
    }
}

/**
 * Holds the ViewModels of the screens shown while unlocked. Survives rotation like any ViewModel,
 * and is emptied at lock so nothing read from the database stays in memory.
 */
class SessionViewModelStore : ViewModel(), ViewModelStoreOwner {
    override var viewModelStore = ViewModelStore()
        private set

    fun reset() {
        viewModelStore.clear()
        viewModelStore = ViewModelStore()
    }

    override fun onCleared() = viewModelStore.clear()
}

/** A screen ViewModel built from the unlocked session's repositories. */
@Composable
inline fun <reified VM : ViewModel> sessionViewModel(crossinline create: (DataContainer, AppContainer) -> VM): VM {
    val data = LocalDataContainer.current
    val app = appContainer()
    return viewModel(factory = viewModelFactory { initializer { create(data, app) } })
}
