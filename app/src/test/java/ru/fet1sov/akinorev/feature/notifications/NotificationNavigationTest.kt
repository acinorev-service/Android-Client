package ru.fet1sov.akinorev.feature.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.fet1sov.akinorev.model.NotificationType

class NotificationNavigationTest {
    private fun item(
        type: NotificationType,
        postId: String? = null,
        commentId: String? = null,
        actorUsername: String = "neo",
    ) = NotificationUi(
        id = "n-1",
        type = type,
        actor = null,
        actorId = "user-2",
        actorUsername = actorUsername,
        postId = postId,
        commentId = commentId,
        title = "",
        body = "",
        isRead = false,
        createdAtMillis = 0L,
    )

    @Test
    fun likeOnComment_opensPostWithComment() {
        val target = item(
            type = NotificationType.Like,
            postId = "post-1",
            commentId = "comment-1",
        ).primaryTarget()

        assertEquals(NotificationTarget.Post("post-1", "comment-1"), target)
    }

    @Test
    fun likeOnPost_opensPostWithoutComment() {
        val target = item(type = NotificationType.Like, postId = "post-1").primaryTarget()

        assertEquals(NotificationTarget.Post("post-1", null), target)
    }

    @Test
    fun commentReplyMention_openTheirPostAndComment() {
        listOf(NotificationType.Comment, NotificationType.Reply, NotificationType.Mention).forEach { type ->
            val target = item(type = type, postId = "post-1", commentId = "comment-2").primaryTarget()
            assertEquals(NotificationTarget.Post("post-1", "comment-2"), target)
        }
    }

    @Test
    fun postAndFollowWithoutPost_openProfile() {
        listOf(NotificationType.Follow, NotificationType.Block, NotificationType.Post).forEach { type ->
            val target = item(type = type, actorUsername = "neo").primaryTarget()
            assertEquals(NotificationTarget.Profile("neo"), target)
            assertFalse(item(type = type).opensPost())
        }
    }

    @Test
    fun broadcast_hasNoTarget() {
        val broadcast = item(type = NotificationType.Broadcast, actorUsername = "")

        assertEquals(NotificationTarget.None, broadcast.primaryTarget())
        assertFalse(broadcast.opensPost())
    }

    @Test
    fun postTypeWithoutActor_fallsBackToNone() {
        val follow = item(type = NotificationType.Follow, actorUsername = "")

        assertEquals(NotificationTarget.None, follow.primaryTarget())
    }

    @Test
    fun likeWithoutPost_fallsBackToProfile() {
        val like = item(type = NotificationType.Like, actorUsername = "neo")

        assertTrue(like.opensPost())
        assertEquals(NotificationTarget.Profile("neo"), like.primaryTarget())
    }

    @Test
    fun blankCommentId_isTreatedAsAbsent() {
        val target = item(
            type = NotificationType.Like,
            postId = "post-1",
            commentId = "  ",
        ).primaryTarget()

        assertEquals(NotificationTarget.Post("post-1", null), target)
    }
}
