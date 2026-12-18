package ru.fet1sov.akinorev.data.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.fet1sov.akinorev.data.remote.dto.PostCommentDto
import ru.fet1sov.akinorev.data.remote.dto.PostDto
import ru.fet1sov.akinorev.data.remote.dto.PostImageDto

class CommunityMappingTest {
    @Test
    fun postMapping_readsScheduledAt() {
        val post = PostDto(
            id = "post-1",
            content = mapOf("ru" to "Текст"),
            scheduledAt = "2026-12-20T10:00:00Z",
        ).toDomain()

        assertEquals(1_797_760_800_000L, post?.scheduledAtMillis)
    }

    @Test
    fun postMapping_keepsPublishedPostsWithoutSchedule() {
        val post = PostDto(
            id = "post-1",
            content = mapOf("ru" to "Текст"),
            createdAt = "2026-12-17T10:00:00Z",
        ).toDomain()

        assertNull(post?.scheduledAtMillis)
        assertEquals(1_797_501_600_000L, post?.createdAtMillis)
    }

    @Test
    fun commentMapping_readsImages() {
        val comment = PostCommentDto(
            id = "comment-1",
            postId = "post-1",
            content = "Текст",
            images = listOf(
                PostImageDto(url = "https://cdn.example/f/1.jpg", mime = "image/jpeg", size = 64),
            ),
        ).toDomain()

        assertEquals(1, comment?.images?.size)
        assertEquals("https://cdn.example/f/1.jpg", comment?.images?.first()?.url)
        assertEquals("image/jpeg", comment?.images?.first()?.mime)
        assertEquals(64L, comment?.images?.first()?.size)
    }

    @Test
    fun commentMapping_handlesMissingImages() {
        val comment = PostCommentDto(
            id = "comment-1",
            postId = "post-1",
            content = "Текст",
        ).toDomain()

        assertTrue(comment?.images.isNullOrEmpty())
    }
}
