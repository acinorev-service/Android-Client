package ru.fet1sov.akinorev.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import ru.fet1sov.akinorev.feature.community.CommunityScreen
import ru.fet1sov.akinorev.feature.community.PostDetailScreen
import ru.fet1sov.akinorev.feature.developers.DeveloperProfileScreen
import ru.fet1sov.akinorev.feature.emojis.EmojiCreateScreen
import ru.fet1sov.akinorev.feature.emojis.EmojisScreen
import ru.fet1sov.akinorev.feature.games.GamesScreen
import ru.fet1sov.akinorev.feature.games.play.PlayScreen
import ru.fet1sov.akinorev.feature.home.HomeScreen
import ru.fet1sov.akinorev.feature.inventory.InventoryScreen
import ru.fet1sov.akinorev.feature.legal.DevelopersApiScreen
import ru.fet1sov.akinorev.feature.legal.DevelopersGamesScreen
import ru.fet1sov.akinorev.feature.legal.DevelopersHubScreen
import ru.fet1sov.akinorev.feature.legal.LegalDocumentScreen
import ru.fet1sov.akinorev.feature.legal.LegalDocumentType
import ru.fet1sov.akinorev.feature.legal.LegalDocumentsScreen
import ru.fet1sov.akinorev.feature.legal.LegalHubScreen
import ru.fet1sov.akinorev.feature.legal.LegalViewModel
import ru.fet1sov.akinorev.feature.menu.MenuScreen
import ru.fet1sov.akinorev.feature.messages.MessagesScreen
import ru.fet1sov.akinorev.feature.messages.chat.ChatScreen
import ru.fet1sov.akinorev.feature.notifications.NotificationsScreen
import ru.fet1sov.akinorev.feature.payments.PaymentScreen
import ru.fet1sov.akinorev.feature.profile.ProfileScreen
import ru.fet1sov.akinorev.feature.settings.SettingsScreen
import ru.fet1sov.akinorev.feature.update.UpdateViewModel
import ru.fet1sov.akinorev.feature.wallet.WalletScreen
import ru.fet1sov.akinorev.model.CommunityDestination
import ru.fet1sov.akinorev.model.ChatDestination
import ru.fet1sov.akinorev.model.DeveloperProfileDestination
import ru.fet1sov.akinorev.model.DevelopersApiDestination
import ru.fet1sov.akinorev.model.DevelopersDestination
import ru.fet1sov.akinorev.model.DevelopersGamesDestination
import ru.fet1sov.akinorev.model.EmojiCreateDestination
import ru.fet1sov.akinorev.model.EmojisDestination
import ru.fet1sov.akinorev.model.GamesDestination
import ru.fet1sov.akinorev.model.HomeDestination
import ru.fet1sov.akinorev.model.InventoryDestination
import ru.fet1sov.akinorev.model.LegalCommunityDestination
import ru.fet1sov.akinorev.model.LegalDocumentsDestination
import ru.fet1sov.akinorev.model.LegalInfoDestination
import ru.fet1sov.akinorev.model.LegalOfferDestination
import ru.fet1sov.akinorev.model.LegalPersonalDestination
import ru.fet1sov.akinorev.model.LegalTermsDestination
import ru.fet1sov.akinorev.model.MenuDestination
import ru.fet1sov.akinorev.model.MessagesDestination
import ru.fet1sov.akinorev.model.NotificationsDestination
import ru.fet1sov.akinorev.model.PaymentDestination
import ru.fet1sov.akinorev.model.PaymentKind
import ru.fet1sov.akinorev.model.PlayDestination
import ru.fet1sov.akinorev.model.PostDestination
import ru.fet1sov.akinorev.model.ProfileDestination
import ru.fet1sov.akinorev.model.SettingsDestination
import ru.fet1sov.akinorev.model.WalletDestination
import ru.fet1sov.akinorev.ui.system.LocalUiAnimationsEnabled

private const val ChatEnterMillis = 280
private const val ChatExitMillis = 260
private const val ChatFadeMillis = 200

@Composable
fun AcinorevNavHost(
    navController: NavHostController,
    updateViewModel: UpdateViewModel,
    modifier: Modifier = Modifier.fillMaxSize(),
) {
    val animationsEnabled = LocalUiAnimationsEnabled.current
    val legalViewModel: LegalViewModel = viewModel(factory = LegalViewModel.Factory)
    val navigationActions = rememberNavigationActions(navController)
    val menuActions = rememberMenuNavigationActions(
        navController = navController,
        navigationActions = navigationActions,
    )

    NavHost(
        navController = navController,
        startDestination = HomeDestination,
        modifier = modifier,
        enterTransition = {
            if (animationsEnabled) {
                fadeIn(tween(220)) + slideInVertically(tween(280)) { it / 10 }
            } else {
                EnterTransition.None
            }
        },
        exitTransition = {
            if (animationsEnabled) fadeOut(tween(140)) else ExitTransition.None
        },
        popEnterTransition = {
            if (animationsEnabled) fadeIn(tween(220)) else EnterTransition.None
        },
        popExitTransition = {
            if (animationsEnabled) fadeOut(tween(140)) else ExitTransition.None
        },
    ) {
        composable<HomeDestination> {
            HomeScreen(
                onPlay = { gameId, title ->
                    navController.navigate(PlayDestination(gameId = gameId, title = title))
                },
                onOpenUser = { username ->
                    navController.navigate(ProfileDestination(username = username))
                },
                onOpenDeveloper = { developerId ->
                    navController.navigate(DeveloperProfileDestination(developerId = developerId)) {
                        launchSingleTop = true
                    }
                },
                onOpenCommunity = {
                    navController.navigate(CommunityDestination) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable<MessagesDestination> {
            MessagesScreen(
                onOpenConversation = { conversationId ->
                    navController.navigate(ChatDestination(conversationId = conversationId))
                },
            )
        }
        composable<ChatDestination>(
            enterTransition = {
                if (animationsEnabled) {
                    slideInHorizontally(tween(ChatEnterMillis)) { it / 4 } + fadeIn(tween(ChatFadeMillis))
                } else {
                    EnterTransition.None
                }
            },
            exitTransition = {
                if (animationsEnabled) fadeOut(tween(ChatFadeMillis)) else ExitTransition.None
            },
            popEnterTransition = {
                if (animationsEnabled) fadeIn(tween(ChatFadeMillis)) else EnterTransition.None
            },
            popExitTransition = {
                if (animationsEnabled) {
                    slideOutHorizontally(tween(ChatExitMillis)) { it / 4 } + fadeOut(tween(ChatFadeMillis))
                } else {
                    ExitTransition.None
                }
            },
        ) { entry ->
            val destination = entry.toRoute<ChatDestination>()
            ChatScreen(
                conversationId = destination.conversationId,
                onBack = { navController.popBackStack() },
                onOpenProfile = menuActions::openProfile,
                onOpenGame = { gameId, title, room ->
                    navController.navigate(PlayDestination(gameId = gameId, title = title, room = room))
                },
            )
        }
        composable<MenuDestination> {
            MenuScreen(
                onOpenEntry = menuActions::open,
                onOpenProfile = menuActions::openProfile,
                onOpenPayment = menuActions::openPayment,
            )
        }
        composable<WalletDestination> {
            WalletScreen(
                onBack = { navController.popBackStack() },
                onOpenPayment = menuActions::openPayment,
            )
        }
        composable<PaymentDestination> { entry ->
            val destination = entry.toRoute<PaymentDestination>()
            PaymentScreen(
                paymentId = destination.paymentId,
                confirmationUrl = destination.confirmationUrl,
                kind = PaymentKind.fromRoute(destination.kind),
                onClose = { navController.popBackStack() },
            )
        }
        composable<GamesDestination> {
            GamesScreen(
                onPlay = { gameId, title ->
                    navController.navigate(PlayDestination(gameId = gameId, title = title))
                },
                onOpenCatalog = {
                    navigationActions.navigateToTopLevelDestination(HomeDestination)
                },
            )
        }
        composable<PlayDestination> { entry ->
            val destination = entry.toRoute<PlayDestination>()
            PlayScreen(
                gameId = destination.gameId,
                title = destination.title,
                room = destination.room,
                onBack = { navController.popBackStack() },
                onOpenDeveloper = { developerId ->
                    navController.navigate(DeveloperProfileDestination(developerId = developerId)) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable<DeveloperProfileDestination> { entry ->
            val destination = entry.toRoute<DeveloperProfileDestination>()
            DeveloperProfileScreen(
                developerId = destination.developerId,
                onBack = { navController.popBackStack() },
                onPlay = { gameId, title ->
                    navController.navigate(PlayDestination(gameId = gameId, title = title))
                },
            )
        }
        composable<NotificationsDestination> {
            NotificationsScreen(
                onOpenProfile = menuActions::openProfile,
                onOpenPost = { postId, commentId ->
                    navController.navigate(
                        PostDestination(postId = postId, commentId = commentId),
                    )
                },
            )
        }
        composable<PostDestination> { entry ->
            val destination = entry.toRoute<PostDestination>()
            PostDetailScreen(
                postId = destination.postId,
                commentId = destination.commentId,
                onBack = { navController.popBackStack() },
                onOpenProfile = { username ->
                    navController.navigate(ProfileDestination(username)) {
                        launchSingleTop = true
                    }
                },
            )
        }
        composable<CommunityDestination> {
            CommunityScreen(onOpenProfile = menuActions::openProfile)
        }
        composable<EmojisDestination> {
            EmojisScreen(
                onOpenCreate = menuActions::openEmojiCreate,
                onOpenProfile = menuActions::openProfile,
            )
        }
        composable<EmojiCreateDestination> {
            EmojiCreateScreen(onClose = menuActions::closeEmojiCreate)
        }
        composable<SettingsDestination> {
            SettingsScreen(updateViewModel = updateViewModel)
        }
        composable<InventoryDestination> {
            InventoryScreen(onBack = { navController.popBackStack() })
        }
        composable<LegalInfoDestination> {
            LegalHubScreen(
                onOpenDocuments = { navController.navigate(LegalDocumentsDestination) },
                onOpenDevelopers = { navController.navigate(DevelopersDestination) },
                viewModel = legalViewModel,
            )
        }
        composable<LegalDocumentsDestination> {
            LegalDocumentsScreen(
                onBack = { navController.popBackStack() },
                onOpenDocument = { type ->
                    val destination = when (type) {
                        LegalDocumentType.Community -> LegalCommunityDestination
                        LegalDocumentType.Terms -> LegalTermsDestination
                        LegalDocumentType.Personal -> LegalPersonalDestination
                        LegalDocumentType.Offer -> LegalOfferDestination
                    }
                    navController.navigate(destination)
                },
                viewModel = legalViewModel,
            )
        }
        composable<LegalCommunityDestination> {
            LegalDocumentScreen(
                type = LegalDocumentType.Community,
                onBack = { navController.popBackStack() },
                onOpenCommunity = {},
                viewModel = legalViewModel,
            )
        }
        composable<LegalTermsDestination> {
            LegalDocumentScreen(
                type = LegalDocumentType.Terms,
                onBack = { navController.popBackStack() },
                onOpenCommunity = {
                    navController.navigate(LegalCommunityDestination) { launchSingleTop = true }
                },
                viewModel = legalViewModel,
            )
        }
        composable<LegalPersonalDestination> {
            LegalDocumentScreen(
                type = LegalDocumentType.Personal,
                onBack = { navController.popBackStack() },
                onOpenCommunity = {
                    navController.navigate(LegalCommunityDestination) { launchSingleTop = true }
                },
                viewModel = legalViewModel,
            )
        }
        composable<LegalOfferDestination> {
            LegalDocumentScreen(
                type = LegalDocumentType.Offer,
                onBack = { navController.popBackStack() },
                onOpenCommunity = {
                    navController.navigate(LegalCommunityDestination) { launchSingleTop = true }
                },
                viewModel = legalViewModel,
            )
        }
        composable<DevelopersDestination> {
            DevelopersHubScreen(
                onBack = { navController.popBackStack() },
                onOpenApi = { navController.navigate(DevelopersApiDestination) },
                onOpenGames = { navController.navigate(DevelopersGamesDestination) },
                viewModel = legalViewModel,
            )
        }
        composable<DevelopersApiDestination> {
            DevelopersApiScreen(
                onBack = { navController.popBackStack() },
                viewModel = legalViewModel,
            )
        }
        composable<DevelopersGamesDestination> {
            DevelopersGamesScreen(
                onBack = { navController.popBackStack() },
                viewModel = legalViewModel,
            )
        }
        composable<ProfileDestination> { entry ->
            val destination = entry.toRoute<ProfileDestination>()
            ProfileScreen(
                username = destination.username,
                onOpenProfile = { username ->
                    if (!username.equals(destination.username, ignoreCase = true)) {
                        navController.navigate(ProfileDestination(username))
                    }
                },
                onProfileRenamed = { username ->
                    navController.navigate(ProfileDestination(username)) {
                        popUpTo<ProfileDestination> { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onOpenChat = { conversationId ->
                    navController.navigate(ChatDestination(conversationId = conversationId))
                },
            )
        }
    }
}
