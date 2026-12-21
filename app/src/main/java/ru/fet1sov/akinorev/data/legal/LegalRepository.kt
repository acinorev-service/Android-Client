package ru.fet1sov.akinorev.data.legal

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import ru.fet1sov.akinorev.model.GameDocSection
import ru.fet1sov.akinorev.model.LegalContent

interface LegalRepository {
    suspend fun load(language: String): LegalContent
}

class DefaultLegalRepository(
    context: Context,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
    },
) : LegalRepository {
    private val assets = context.applicationContext.assets

    override suspend fun load(language: String): LegalContent = withContext(Dispatchers.IO) {
        val locale = if (language.lowercase().startsWith("ru")) "ru" else "en"
        val legal = readAsset("legal/legal_$locale.json", LegalContent.serializer())
        val gameDocs = readAsset("legal/game_docs_$locale.json", ListSerializer(GameDocSection.serializer()))
        legal.copy(gameDocs = gameDocs)
    }

    private fun <T> readAsset(path: String, serializer: KSerializer<T>): T =
        assets.open(path).bufferedReader(Charsets.UTF_8).use { reader ->
            json.decodeFromString(serializer, reader.readText())
        }
}
