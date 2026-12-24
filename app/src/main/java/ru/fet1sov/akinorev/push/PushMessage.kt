package ru.fet1sov.akinorev.push

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

data class PushMessage(
    val title: String = "",
    val body: String = "",
    val tag: String? = null,
    val url: String? = null,
    val type: String? = null,
    val conversationId: String? = null,
    val notificationId: String? = null,
    val avatar: String? = null,
    val avatarUserId: String? = null,
    val data: Map<String, String> = emptyMap(),
)

object PushPayloadParser {
    private val json = Json { ignoreUnknownKeys = true }

    private val rootKeys = listOf(
        "title",
        "body",
        "tag",
        "url",
        "type",
        "conversation_id",
        "notification_id",
        "avatar",
        "avatar_user_id",
    )

    fun parseJson(raw: String): PushMessage? {
        val root = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return null
        val merged = mutableMapOf<String, String>()
        (root["data"] as? JsonObject)?.forEach { (key, value) ->
            primitive(value)?.let { merged[key] = it }
        }
        rootKeys.forEach { key ->
            primitive(root[key])?.let { merged[key] = it }
        }
        return fromData(merged)
    }

    fun fromData(
        values: Map<String, String>,
        fallbackTitle: String? = null,
        fallbackBody: String? = null,
    ): PushMessage? {
        val data = values.filterValues { it.isNotBlank() }
        if (data.isEmpty() && fallbackTitle.isNullOrBlank() && fallbackBody.isNullOrBlank()) return null
        return PushMessage(
            title = data["title"] ?: fallbackTitle.orEmpty(),
            body = data["body"] ?: fallbackBody.orEmpty(),
            tag = data["tag"],
            url = data["url"],
            type = data["type"],
            conversationId = data["conversation_id"],
            notificationId = data["notification_id"],
            avatar = data["avatar"],
            avatarUserId = data["avatar_user_id"],
            data = data,
        )
    }

    private fun primitive(element: JsonElement?): String? {
        val primitive = element as? JsonPrimitive ?: return null
        return primitive.contentOrNull
    }
}
