package ru.fet1sov.akinorev.feature.messages

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.fet1sov.akinorev.model.GroupMember

class GroupTypingUiTest {
    @Test
    fun resolvesTypingUsersFromGroupMembers() {
        val members = listOf(
            GroupMember(
                userId = "u1",
                username = "alice",
                avatar = "https://cdn.example/alice.png",
                role = "owner",
                isOwner = true,
                isSubscribed = true,
                nameColor = "#ff0000",
                nameAnimation = "gradient",
            ),
            GroupMember(
                userId = "u2",
                username = "bob",
                avatar = "",
                role = "member",
                isOwner = false,
                isSubscribed = false,
                nameColor = "",
                nameAnimation = "",
            ),
        )

        val users = resolveGroupTypingUsers(listOf("u1", "u2"), members)

        assertEquals(2, users.size)
        assertEquals("alice", users[0].username)
        assertEquals("https://cdn.example/alice.png", users[0].avatar)
        assertTrue(users[0].isSubscribed)
        assertEquals("#ff0000", users[0].nameColor)
        assertEquals("gradient", users[0].nameAnimation)
        assertEquals("bob", users[1].username)
    }

    @Test
    fun keepsUnknownTypingUserWithEmptyProfile() {
        val users = resolveGroupTypingUsers(listOf("missing"), emptyList())

        assertEquals(1, users.size)
        assertEquals("missing", users[0].userId)
        assertEquals("", users[0].username)
        assertEquals("", users[0].avatar)
    }

    @Test
    fun returnsEmptyListWithoutTypingUsers() {
        assertTrue(resolveGroupTypingUsers(emptyList(), emptyList()).isEmpty())
    }
}
