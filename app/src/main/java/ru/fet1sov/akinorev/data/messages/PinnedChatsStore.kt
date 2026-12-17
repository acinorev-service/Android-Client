package ru.fet1sov.akinorev.data.messages

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Закреплённые переписки и их порядок: источник — учётная запись на сервере
// (/messages/pinned), как usePinnedChats в вебе.
class PinnedChatsStore {
    private val mutableIds = MutableStateFlow<List<String>>(emptyList())
    val ids: StateFlow<List<String>> = mutableIds.asStateFlow()

    fun isPinned(id: String): Boolean = id in mutableIds.value

    fun setAll(ids: List<String>) {
        mutableIds.value = ids.distinct()
    }

    // Свежее закрепление ставится в начало — его видно сразу.
    fun pin(id: String) {
        if (isPinned(id)) return
        mutableIds.value = listOf(id) + mutableIds.value
    }

    fun unpin(id: String) {
        mutableIds.value = mutableIds.value - id
    }

    fun toggle(id: String) {
        if (isPinned(id)) unpin(id) else pin(id)
    }

    fun setOrder(ids: List<String>) {
        mutableIds.value = ids.distinct()
    }
}
