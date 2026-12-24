package ru.fet1sov.akinorev.push

object ActiveChatTracker {
    @Volatile
    var conversationId: String? = null
        private set

    fun enter(id: String) {
        conversationId = id
    }

    fun leave(id: String) {
        if (conversationId == id) conversationId = null
    }
}
