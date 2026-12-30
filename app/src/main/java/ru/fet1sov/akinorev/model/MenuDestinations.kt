package ru.fet1sov.akinorev.model

import kotlinx.serialization.Serializable

@Serializable
data object NotificationsDestination {
    val path: String = "/notifications"
}

@Serializable
data object CommunityDestination {
    val path: String = "/community"
}

@Serializable
data object EmojisDestination {
    val path: String = "/emojis"
}

@Serializable
data object EmojiCreateDestination {
    val path: String = "/emojis/create"
}

@Serializable
data object SettingsDestination {
    val path: String = "/settings"
}

@Serializable
data object InventoryDestination {
    val path: String = "/inv"
}

@Serializable
data object LegalInfoDestination {
    val path: String = "/legal"
}

@Serializable
data object LegalDocumentsDestination {
    val path: String = "/legal/documents"
}

@Serializable
data object LegalTermsDestination {
    val path: String = "/legal/terms"
}

@Serializable
data object LegalOfferDestination {
    val path: String = "/legal/offer"
}

@Serializable
data object LegalPersonalDestination {
    val path: String = "/legal/personal"
}

@Serializable
data object LegalCommunityDestination {
    val path: String = "/legal/community"
}

@Serializable
data object DevelopersDestination {
    val path: String = "/docs"
}

@Serializable
data object DevelopersApiDestination {
    val path: String = "/docs/api"
}

@Serializable
data object DevelopersGamesDestination {
    val path: String = "/docs/games"
}

@Serializable
data object WalletDestination {
    val path: String = "/wallet"
}

@Serializable
data class PaymentDestination(
    val paymentId: String,
    val confirmationUrl: String,
    val kind: String,
) {
    val path: String
        get() = "/payments/$paymentId"
}

@Serializable
data class ProfileDestination(
    val username: String,
) {
    val path: String
        get() = "/profile/$username"
}

@Serializable
data class DeveloperProfileDestination(
    val developerId: String,
) {
    val path: String
        get() = "/developers/$developerId"
}

@Serializable
data class ChatDestination(
    val conversationId: String,
) {
    val path: String
        get() = "/messages/$conversationId"
}

@Serializable
data class PostDestination(
    val postId: String,
    val commentId: String? = null,
) {
    val path: String
        get() = "/post/$postId"
}
