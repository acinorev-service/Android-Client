package ru.fet1sov.akinorev.push

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PushPayloadParserTest {
    @Test
    fun parseJson_readsMetadataAndNestedData() {
        val raw = """
            {
              "title": "Алиса",
              "body": "Изображение",
              "tag": "dm-1",
              "url": "/messages?chat=1",
              "type": "message",
              "data": {
                "conversation_id": "1",
                "notification_id": "n-1",
                "avatar": "https://cdn.example/a.png",
                "avatar_user_id": "u-1",
                "attachment": "image"
              }
            }
        """.trimIndent()

        val message = PushPayloadParser.parseJson(raw)

        assertEquals("Алиса", message?.title)
        assertEquals("Изображение", message?.body)
        assertEquals("dm-1", message?.tag)
        assertEquals("/messages?chat=1", message?.url)
        assertEquals("message", message?.type)
        assertEquals("1", message?.conversationId)
        assertEquals("n-1", message?.notificationId)
        assertEquals("https://cdn.example/a.png", message?.avatar)
        assertEquals("u-1", message?.avatarUserId)
        assertEquals("image", message?.data?.get("attachment"))
    }

    @Test
    fun parseJson_returnsNullForInvalidPayload() {
        assertNull(PushPayloadParser.parseJson("not-json"))
    }

    @Test
    fun fromData_readsFcmDataWithFallbackTitleAndBody() {
        val message = PushPayloadParser.fromData(
            values = mapOf(
                "conversation_id" to "c-1",
                "avatar_user_id" to "u-1",
                "tag" to "group-c-1",
                "type" to "mention",
            ),
            fallbackTitle = "Группа",
            fallbackBody = "Вас упомянули",
        )

        assertEquals("Группа", message?.title)
        assertEquals("Вас упомянули", message?.body)
        assertEquals("c-1", message?.conversationId)
        assertEquals("u-1", message?.avatarUserId)
        assertEquals("group-c-1", message?.tag)
        assertEquals("mention", message?.type)
    }

    @Test
    fun fromData_prefersDataTitleAndBody() {
        val message = PushPayloadParser.fromData(
            values = mapOf(
                "title" to "Алиса",
                "body" to "Голосовое сообщение",
                "conversation_id" to "c-2",
            ),
            fallbackTitle = "Fallback",
            fallbackBody = "Fallback body",
        )

        assertEquals("Алиса", message?.title)
        assertEquals("Голосовое сообщение", message?.body)
        assertEquals("c-2", message?.conversationId)
    }

    @Test
    fun fromData_returnsNullWhenEverythingEmpty() {
        assertNull(PushPayloadParser.fromData(emptyMap()))
    }
}
