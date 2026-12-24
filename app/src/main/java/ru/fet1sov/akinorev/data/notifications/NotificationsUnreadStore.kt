package ru.fet1sov.akinorev.data.notifications

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class NotificationsUnreadStore {
    private val mutableUnread = MutableStateFlow(0)
    val unread: StateFlow<Int> = mutableUnread.asStateFlow()
    private val handledIncomingIds = mutableSetOf<String>()

    fun setUnread(count: Int) {
        mutableUnread.value = count.coerceAtLeast(0)
    }

    fun decrement(count: Int) {
        if (count <= 0) return
        mutableUnread.update { (it - count).coerceAtLeast(0) }
    }

    fun onIncoming(id: String, isRead: Boolean) {
        if (isRead || id.isBlank()) return
        if (!handledIncomingIds.add(id)) return
        mutableUnread.update { (it + 1).coerceAtLeast(0) }
    }

    fun clear() {
        mutableUnread.value = 0
        handledIncomingIds.clear()
    }
}
