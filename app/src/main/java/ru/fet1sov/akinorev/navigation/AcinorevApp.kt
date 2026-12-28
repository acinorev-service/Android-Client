package ru.fet1sov.akinorev.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.awaitCancellation
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.feature.navigation.NavigationViewModel
import ru.fet1sov.akinorev.feature.posts.CreatePostDialog
import ru.fet1sov.akinorev.feature.posts.CreatePostEvent
import ru.fet1sov.akinorev.feature.posts.CreatePostViewModel
import ru.fet1sov.akinorev.feature.presence.PresenceViewModel
import ru.fet1sov.akinorev.feature.push.PushTokenViewModel
import ru.fet1sov.akinorev.feature.update.UpdateOverlay
import ru.fet1sov.akinorev.feature.update.UpdateViewModel
import ru.fet1sov.akinorev.model.ChatDestination
import ru.fet1sov.akinorev.model.CreateDestination
import ru.fet1sov.akinorev.model.HomeDestination
import ru.fet1sov.akinorev.model.NotificationsDestination
import ru.fet1sov.akinorev.model.ProfileDestination
import ru.fet1sov.akinorev.push.PushConfig
import ru.fet1sov.akinorev.ui.format.formatScheduledAt
import ru.fet1sov.akinorev.ui.navigation.NavigationScaffold
import java.util.Locale

@Composable
fun AcinorevApp(
    modifier: Modifier = Modifier,
    startOnNotifications: Boolean = false,
    startConversationId: String? = null,
    onStartNavigationConsumed: () -> Unit = {},
    viewModel: NavigationViewModel = viewModel(factory = NavigationViewModel.Factory),
    presenceViewModel: PresenceViewModel = viewModel(factory = PresenceViewModel.Factory),
    pushViewModel: PushTokenViewModel = viewModel(factory = PushTokenViewModel.Factory),
    createPostViewModel: CreatePostViewModel = viewModel(factory = CreatePostViewModel.factory()),
    updateViewModel: UpdateViewModel = viewModel(factory = UpdateViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val createPostState by createPostViewModel.uiState.collectAsStateWithLifecycle()
    val updateState by updateViewModel.state.collectAsStateWithLifecycle()
    val updateMinimized by updateViewModel.minimized.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {},
    )

    LaunchedEffect(lifecycleOwner, presenceViewModel) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            presenceViewModel.start()
            try {
                awaitCancellation()
            } finally {
                presenceViewModel.stop()
            }
        }
    }

    LaunchedEffect(pushViewModel) {
        pushViewModel.refreshToken()
    }

    LaunchedEffect(lifecycleOwner, updateViewModel) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            updateViewModel.checkForUpdates(manual = false)
            awaitCancellation()
        }
    }

    LaunchedEffect(Unit) {
        if (!PushConfig.isConfigured || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return@LaunchedEffect
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val navController = rememberNavController()
    val navigationActions = rememberNavigationActions(navController)
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val selectedDestination = when (val entry = currentBackStackEntry) {
        null -> HomeDestination
        else -> entry.destination.toTopLevelDestination()
    }

    LaunchedEffect(startConversationId, startOnNotifications, navController) {
        val conversationId = startConversationId?.takeIf { it.isNotBlank() }
        if (conversationId != null) {
            navController.navigate(ChatDestination(conversationId = conversationId)) {
                launchSingleTop = true
            }
            onStartNavigationConsumed()
            return@LaunchedEffect
        }
        if (!startOnNotifications) return@LaunchedEffect
        navController.navigate(NotificationsDestination) {
            launchSingleTop = true
        }
        onStartNavigationConsumed()
    }

    LaunchedEffect(createPostViewModel, snackbarHostState) {
        createPostViewModel.events.collect { event ->
            when (event) {
                is CreatePostEvent.Published -> {
                    val scheduledAt = event.scheduledAtMillis
                    val message = if (scheduledAt != null) {
                        context.getString(
                            R.string.community_posts_scheduled_toast_message,
                            formatScheduledAt(scheduledAt, Locale.getDefault()),
                        )
                    } else {
                        context.getString(R.string.community_posts_published_toast)
                    }
                    snackbarHostState.showSnackbar(message)
                    if (scheduledAt == null) {
                        val username = event.post.author.username
                        if (username.isNotBlank()) {
                            val onProfile = navController.currentBackStackEntry
                                ?.destination
                                ?.hasRoute<ProfileDestination>() == true
                            navController.navigate(ProfileDestination(username = username)) {
                                if (onProfile) {
                                    popUpTo<ProfileDestination> { inclusive = true }
                                }
                                launchSingleTop = true
                            }
                        }
                    }
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        NavigationScaffold(
            uiState = uiState,
            selectedDestination = selectedDestination,
            onDestinationSelected = { destination ->
                if (destination is CreateDestination) {
                    createPostViewModel.open()
                } else {
                    navigationActions.navigateToTopLevelDestination(destination)
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(presenceViewModel) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial)
                            presenceViewModel.onUserActivity()
                        }
                    }
                },
        ) {
            AcinorevNavHost(
                navController = navController,
                updateViewModel = updateViewModel,
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 104.dp),
        )

        UpdateOverlay(
            state = updateState,
            minimized = updateMinimized,
            onDismiss = updateViewModel::dismiss,
            onMinimize = updateViewModel::minimize,
            onExpand = updateViewModel::expand,
            onUpdate = updateViewModel::startUpdate,
            onOpenPermissionSettings = updateViewModel::openInstallPermissionSettings,
        )
    }

    if (createPostState.isOpen) {
        CreatePostDialog(
            state = createPostState,
            onDismiss = createPostViewModel::dismiss,
            onTextChange = createPostViewModel::onTextChange,
            onLocaleChange = createPostViewModel::onLocaleChange,
            onImagesPicked = createPostViewModel::onImagesPicked,
            onRemoveImage = createPostViewModel::removeImage,
            onEmojiSelected = createPostViewModel::appendEmoji,
            onOpenSchedule = createPostViewModel::openSchedulePicker,
            onApplySchedule = createPostViewModel::applySchedule,
            onResetSchedule = createPostViewModel::clearSchedule,
            onCloseSchedulePicker = createPostViewModel::closeSchedulePicker,
            onPublish = createPostViewModel::publish,
        )
    }
}
