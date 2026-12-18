package ru.fet1sov.akinorev.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class SuggestedUserDto(
    val id: String = "",
    val username: String = "",
    val avatar: String? = null,
    val bio: String = "",
    @SerialName("is_subscribed") val isSubscribed: Boolean = false,
    @SerialName("name_color") val nameColor: String? = null,
    @SerialName("name_animation") val nameAnimation: String? = null,
    @SerialName("followers_count") val followersCount: Int = 0,
    @SerialName("mutual_followers") val mutualFollowers: Int = 0,
    @SerialName("chat_connected") val chatConnected: Boolean = false,
)

@Serializable
data class UserSuggestionsPayloadDto(
    val users: List<SuggestedUserDto> = emptyList(),
)
