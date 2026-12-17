package ru.fet1sov.akinorev.data.community

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.fet1sov.akinorev.data.remote.dto.PostDto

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
}
