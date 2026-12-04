package to.wim.player.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import to.wim.player.service.QueueService
import to.wim.player.ui.debug.DebugScreen
import to.wim.player.ui.debug.DebugViewModel
import to.wim.player.ui.generator.GeneratorScreen
import to.wim.player.ui.preview.PreviewScreen
import to.wim.player.ui.running.RunningScreen
import to.wim.player.ui.settings.SettingsPageScreen
import to.wim.player.ui.settings.SettingsScreen
import to.wim.player.ui.settings.SettingsViewModel
import to.wim.player.ui.theme.Motion
import to.wim.player.ui.theme.rememberReducedMotion

/**
 * The screens as a small back stack ([BackStack]), with the generator at the bottom. A handful of
 * screens don't need a navigation library. [openQueue] is set when the notification is tapped.
 */
@Composable
fun AppNavigation(
    openQueue: Boolean,
    onQueueOpened: () -> Unit,
) {
    val main: MainViewModel = viewModel()
    val context = LocalContext.current
    var stack by rememberSaveable { mutableStateOf(BackStack.Initial) }
    val current = BackStack.current(stack)

    fun push(destination: Destination) {
        stack = BackStack.push(stack, destination)
    }

    fun pop() {
        stack = BackStack.pop(stack)
    }

    // Keys and sign-in may have changed in Settings: the generator reads what it couldn't before.
    fun leaveSettings() {
        main.refreshAfterSetup()
        pop()
    }

    // Where "Open settings" leads when Spotify isn't connected: straight to the page that connects it.
    val openSpotifySetup = { push(Destination.Page(SettingsPage.Spotify)) }

    LaunchedEffect(openQueue) {
        if (openQueue) {
            stack = BackStack.startWith(Destination.Top(Screen.QUEUE))
            onQueueOpened()
        }
    }
    BackHandler(enabled = stack.size > 1) { pop() }

    val reduced = rememberReducedMotion()
    val offset = with(LocalDensity.current) { 30.dp.roundToPx() }

    AnimatedContent(
        targetState = current,
        transitionSpec = { Motion.sharedAxisX(forward = targetState.order > initialState.order, offsetPx = if (reduced) 0 else offset) },
        label = "screens",
    ) { destination ->
        when (destination) {
            is Destination.Page -> {
                val settings: SettingsViewModel = viewModel()
                SettingsPageScreen(page = destination.page, viewModel = settings, onBack = ::leaveSettings)
                BackHandler { leaveSettings() }
            }
            is Destination.Top ->
                when (destination.screen) {
                    Screen.GENERATOR ->
                        GeneratorScreen(
                            viewModel = main,
                            onOpenSettings = { push(Destination.Top(Screen.SETTINGS)) },
                            onOpenSpotifySetup = openSpotifySetup,
                            onOpenPreview = { push(Destination.Top(Screen.PREVIEW)) },
                            onOpenQueue = { push(Destination.Top(Screen.QUEUE)) },
                        )
                    Screen.PREVIEW ->
                        PreviewScreen(
                            viewModel = main,
                            onBack = ::pop,
                            onQueueStarted = {
                                QueueService.start(context)
                                stack = BackStack.startWith(Destination.Top(Screen.QUEUE))
                            },
                            onOpenSettings = openSpotifySetup,
                        )
                    Screen.QUEUE -> RunningScreen(viewModel = main, onBack = ::pop, onOpenSettings = openSpotifySetup)
                    Screen.SETTINGS -> {
                        val settings: SettingsViewModel = viewModel()
                        SettingsScreen(
                            viewModel = settings,
                            onBack = ::leaveSettings,
                            onOpenPage = { push(Destination.Page(it)) },
                            onOpenDebug = { push(Destination.Top(Screen.DEBUG)) },
                        )
                        BackHandler { leaveSettings() }
                    }
                    Screen.DEBUG -> {
                        val debug: DebugViewModel = viewModel()
                        DebugScreen(viewModel = debug, onBack = ::pop)
                    }
                }
        }
    }
}
