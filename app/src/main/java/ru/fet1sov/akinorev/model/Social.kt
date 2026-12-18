package ru.fet1sov.akinorev.model

data class SuggestedUser(
    val id: String,
    val username: String,
    val avatarPath: String,
    val bio: String,
    val isSubscribed: Boolean,
    val nameColor: String,
    val nameAnimation: String,
    val followersCount: Int,
    val mutualFollowers: Int,
    val chatConnected: Boolean,
)
