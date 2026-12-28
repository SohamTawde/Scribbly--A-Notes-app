package com.example.notes

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.notes.ui.screens.ArchiveScreen
import com.example.notes.ui.screens.DashboardScreen
import com.example.notes.ui.screens.EditorScreen
import com.example.notes.ui.screens.NotebookLaunch
import com.example.notes.ui.screens.VaultScreen
import com.example.notes.ui.viewmodel.NoteViewModel

@Composable
fun MainNavigation(viewModel: NoteViewModel) {
    val backStack = rememberNavBackStack(Splash)

    val activity = androidx.compose.ui.platform.LocalContext.current as androidx.fragment.app.FragmentActivity
    val unlocked = viewModel.vaultOpen
    val privateScreen = backStack.contains(Vault) || (backStack.lastOrNull() is Editor && viewModel.noteIsLocked && viewModel.editingNoteId == (backStack.lastOrNull() as Editor).noteId)
    androidx.compose.runtime.DisposableEffect(activity, privateScreen) {
        val flag = android.view.WindowManager.LayoutParams.FLAG_SECURE
        if (privateScreen) activity.window.addFlags(flag)
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) unlocked.value = false
        }
        activity.lifecycle.addObserver(observer)
        onDispose {
            activity.lifecycle.removeObserver(observer)
            if (privateScreen) activity.window.clearFlags(flag)
        }
    }
    val hidden = privateScreen && !unlocked.value
    if (hidden) {
        androidx.compose.ui.window.Dialog(onDismissRequest = {}, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false)) {
        androidx.compose.material3.Surface(Modifier.fillMaxSize()) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            androidx.compose.material3.Button(onClick = {
                com.example.notes.ui.screens.authenticateBiometric(activity, onSuccess = { unlocked.value = true })
            }) { androidx.compose.material3.Text("Unlock private notes") }
        }
        }
        }
    }

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        transitionSpec = {
            (slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(350)) +
                fadeIn(animationSpec = tween(350))) togetherWith
            (slideOutHorizontally(targetOffsetX = { -it / 3 }, animationSpec = tween(350)) +
                fadeOut(animationSpec = tween(350)))
        },
        popTransitionSpec = {
            (slideInHorizontally(initialOffsetX = { -it / 3 }, animationSpec = tween(350)) +
                fadeIn(animationSpec = tween(350))) togetherWith
            (slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(350)) +
                fadeOut(animationSpec = tween(350)))
        },
        entryProvider = entryProvider {
            entry<Splash> {
                NotebookLaunch(
                    onSplashComplete = {
                        backStack.clear()
                        backStack.add(Main)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
            entry<Main> {
                DashboardScreen(
                    viewModel = viewModel,
                    onNavigateToEditor = { noteId -> backStack.add(Editor(noteId)) },
                    onQuickAction = { action -> backStack.add(Editor(0, action)) },
                    onNavigateToArchive = { backStack.add(Archive) },
                    onNavigateToSettings = { backStack.add(Settings) },
                    onNavigateToVault = { unlocked.value = true; backStack.add(Vault) },
                    modifier = Modifier.fillMaxSize()
                )
            }
            entry<Editor> { key ->
                EditorScreen(
                    noteId = key.noteId,
                    startAction = key.startAction,
                    viewModel = viewModel,
                    onNavigateBack = { backStack.removeLastOrNull() },
                    modifier = Modifier.fillMaxSize()
                )
            }
            entry<Archive> {
                ArchiveScreen(
                    viewModel = viewModel,
                    onNavigateToEditor = { noteId -> backStack.add(Editor(noteId)) },
                    onNavigateBack = { backStack.removeLastOrNull() },
                    modifier = Modifier.fillMaxSize()
                )
            }
            entry<Settings> {
                com.example.notes.ui.screens.SettingsScreen(
                    viewModel = viewModel,
                    onNavigateBack = { backStack.removeLastOrNull() },
                    modifier = Modifier.fillMaxSize()
                )
            }
            entry<Vault> {
                VaultScreen(
                    viewModel = viewModel,
                    onNavigateToEditor = { noteId -> backStack.add(Editor(noteId)) },
                    onNavigateBack = { backStack.removeLastOrNull() },
                    modifier = Modifier.fillMaxSize()
                )
            }
        },
        modifier = Modifier.fillMaxSize().then(if (hidden) Modifier.graphicsLayer { alpha = 0f } else Modifier)
    )
}
