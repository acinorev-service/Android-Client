package ru.fet1sov.akinorev.navigation

import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import ru.fet1sov.akinorev.model.CommunityDestination
import ru.fet1sov.akinorev.model.ChatDestination
import ru.fet1sov.akinorev.model.CreateDestination
import ru.fet1sov.akinorev.model.DevelopersApiDestination
import ru.fet1sov.akinorev.model.DevelopersDestination
import ru.fet1sov.akinorev.model.DeveloperProfileDestination
import ru.fet1sov.akinorev.model.DevelopersGamesDestination
import ru.fet1sov.akinorev.model.EmojiCreateDestination
import ru.fet1sov.akinorev.model.EmojisDestination
import ru.fet1sov.akinorev.model.GamesDestination
import ru.fet1sov.akinorev.model.HomeDestination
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
import ru.fet1sov.akinorev.model.PlayDestination
import ru.fet1sov.akinorev.model.PostDestination
import ru.fet1sov.akinorev.model.ProfileDestination
import ru.fet1sov.akinorev.model.SettingsDestination
import ru.fet1sov.akinorev.model.TopLevelDestination
import ru.fet1sov.akinorev.model.WalletDestination

fun NavDestination.toTopLevelDestination(): TopLevelDestination? = when {
    hasRoute<HomeDestination>() -> HomeDestination
    hasRoute<MessagesDestination>() -> MessagesDestination
    hasRoute<CreateDestination>() -> CreateDestination
    hasRoute<MenuDestination>() -> MenuDestination
    hasRoute<GamesDestination>() -> GamesDestination
    hasRoute<PlayDestination>() -> null
    hasRoute<ChatDestination>() -> null
    hasRoute<WalletDestination>() -> null
    hasRoute<PaymentDestination>() -> null
    hasRoute<NotificationsDestination>() -> MenuDestination
    hasRoute<CommunityDestination>() -> MenuDestination
    hasRoute<EmojisDestination>() -> MenuDestination
    hasRoute<EmojiCreateDestination>() -> MenuDestination
    hasRoute<SettingsDestination>() -> MenuDestination
    hasRoute<ProfileDestination>() -> MenuDestination
    hasRoute<DeveloperProfileDestination>() -> MenuDestination
    hasRoute<PostDestination>() -> MenuDestination
    hasRoute<LegalInfoDestination>() -> MenuDestination
    hasRoute<LegalDocumentsDestination>() -> MenuDestination
    hasRoute<LegalTermsDestination>() -> MenuDestination
    hasRoute<LegalOfferDestination>() -> MenuDestination
    hasRoute<LegalPersonalDestination>() -> MenuDestination
    hasRoute<LegalCommunityDestination>() -> MenuDestination
    hasRoute<DevelopersDestination>() -> MenuDestination
    hasRoute<DevelopersApiDestination>() -> MenuDestination
    hasRoute<DevelopersGamesDestination>() -> MenuDestination
    else -> null
}
