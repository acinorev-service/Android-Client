package ru.fet1sov.akinorev.data.messages

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.fet1sov.akinorev.data.remote.dto.ConversationDto
import ru.fet1sov.akinorev.data.remote.dto.DmMessageDto
import ru.fet1sov.akinorev.data.remote.dto.GroupMemberDto
import ru.fet1sov.akinorev.data.remote.dto.MessageAttachmentDto
import ru.fet1sov.akinorev.data.remote.dto.MessageServiceEventDto
import ru.fet1sov.akinorev.data.remote.dto.MessageTranscriptDto
import ru.fet1sov.akinorev.model.AttachmentKind
import ru.fet1sov.akinorev.model.ConversationKind
import ru.fet1sov.akinorev.model.DmMessage
import ru.fet1sov.akinorev.model.MessageDelivery
import ru.fet1sov.akinorev.model.attachmentKind

class MessagesMappingTest {
    @Test
    fun mapsConversationNotesAndGroupMembers() {
        val dto = ConversationDto(
            id = "c1",
            peerUsername = "alice",
            peerIsService = true,
            kind = "group",
            title = "Friends",
            memberCount = 2,
            members = listOf(
                GroupMemberDto(userId = "u1", username = "alice", role = "owner", isOwner = true),
                GroupMemberDto(userId = "u2", username = "bob", role = "member"),
            ),
        )
        val domain = dto.toDomain()!!
        assertTrue(domain.peerIsService)
        assertEquals(ConversationKind.Group, domain.kind)
        assertEquals(2, domain.members.size)
        assertTrue(domain.members.first().isOwner)
        assertEquals("Friends", domain.displayName)

        val notes = ConversationDto(id = "c2", peerUsername = "me", isNotes = true).toDomain()!!
        assertTrue(notes.isNotes)
        assertEquals("", notes.displayName)
    }

    @Test
    fun mapsMessageAttachmentsTranscriptsAndSchedule() {
        val dto = DmMessageDto(
            id = "m1",
            conversationId = "c1",
            senderId = "u1",
            createdAt = "2026-12-17T10:00:00Z",
            scheduledAt = "2026-12-18T10:00:00Z",
            attachments = listOf(
                MessageAttachmentDto(
                    url = "https://cdn/a.bin",
                    iv = "iv",
                    mime = "audio/mp4",
                    size = 100,
                    durationMs = 5400,
                    originalSize = 90,
                ),
                MessageAttachmentDto(
                    url = "https://cdn/b.bin",
                    iv = "iv2",
                    mime = "image/jpeg",
                    size = 20,
                ),
            ),
            transcripts = listOf(MessageTranscriptDto(index = 0, text = "hello")),
        )
        val domain = dto.toDomain()!!
        assertEquals(2, domain.allAttachments.size)
        assertEquals(AttachmentKind.Audio, attachmentKind(domain.allAttachments[0].mime))
        assertEquals(5400, domain.allAttachments[0].durationMs)
        assertEquals(1, domain.images.size)
        assertEquals(1, domain.files.size)
        assertEquals("hello", domain.transcriptFor(0))
        assertEquals("", domain.transcriptFor(1))
        assertEquals("2026-12-18T10:00:00Z", formatIsoForTest(domain.scheduledAtMillis))
    }

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun decodesServiceEventFromWire() {
        val dto = json.decodeFromString<DmMessageDto>(
            """
            {
              "id": "m4",
              "conversation_id": "c1",
              "sender_id": "service",
              "service_event": {
                "kind": "game_rejected",
                "game_id": "g2",
                "game_title": "Cool Game",
                "game_icon": "https://cdn/icon.png",
                "comment": "No"
              }
            }
            """.trimIndent(),
        )
        val event = dto.toDomain()!!.serviceEvent!!
        assertEquals("game_rejected", event.kind)
        assertEquals("g2", event.gameId)
        assertEquals("Cool Game", event.gameTitle)
        assertEquals("https://cdn/icon.png", event.gameIcon)
        assertEquals("No", event.comment)
        assertTrue(event.isRejected)
        assertTrue(!event.isVersion)
    }

    @Test
    fun mapsServiceModerationEvent() {
        val dto = DmMessageDto(
            id = "m3",
            conversationId = "c1",
            senderId = "service",
            serviceEvent = MessageServiceEventDto(
                kind = "version_rejected",
                gameId = "g1",
                gameTitle = "My Game",
                gameIcon = "https://cdn/icon.png",
                versionName = "1.2.0",
                comment = "Fix the store page",
            ),
        )
        val event = dto.toDomain()!!.serviceEvent!!
        assertEquals("version_rejected", event.kind)
        assertEquals("g1", event.gameId)
        assertEquals("My Game", event.gameTitle)
        assertEquals("https://cdn/icon.png", event.gameIcon)
        assertEquals("1.2.0", event.versionName)
        assertEquals("Fix the store page", event.comment)
        assertTrue(event.isVersion)
        assertTrue(event.isRejected)
        assertTrue(event.isSupported)
    }

    @Test
    fun legacyImageFieldsBecomeAttachment() {
        val message = DmMessage(
            id = "m2",
            conversationId = "c1",
            senderId = "u1",
            ciphertext = "",
            iv = "",
            createdAtMillis = 0,
            readAtMillis = null,
            editedAtMillis = null,
            pinnedAtMillis = null,
            imageUrl = "https://cdn/legacy",
            imageIv = "iv",
            imageMime = "image/png",
            imageSize = 10,
            attachments = emptyList(),
            quote = null,
            noPreview = false,
            lowBattery = false,
            forwarded = false,
            forwardedFrom = "",
            forwardedAvatar = "",
            forwardedFromId = "",
            forwardedNameColor = "",
            forwardedNameAnimation = "",
            reactions = emptyList(),
            delivery = MessageDelivery.Sent,
            text = "",
        )
        assertEquals(1, message.allAttachments.size)
        assertEquals(1, message.images.size)
        assertEquals("image/png", message.images.single().mime)
        assertTrue(message.files.isEmpty())
    }

    private fun formatIsoForTest(millis: Long?): String? =
        millis?.let { java.time.Instant.ofEpochMilli(it).toString() }
}
