package ru.fet1sov.akinorev.data.links

import ru.fet1sov.akinorev.model.LinkPreview

interface LinkPreviewRepository {
    suspend fun load(url: String): LinkPreview?
}
