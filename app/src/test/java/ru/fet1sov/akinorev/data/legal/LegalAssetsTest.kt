package ru.fet1sov.akinorev.data.legal

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.fet1sov.akinorev.model.GameDocSection
import ru.fet1sov.akinorev.model.LegalContent
import java.io.File

class LegalAssetsTest {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
        coerceInputValues = true
    }

    @Test
    fun legalAndGameDocsAssets_parseForBothLocales() {
        listOf("en", "ru").forEach { language ->
            val legal = json.decodeFromString(
                LegalContent.serializer(),
                assetFile("legal_$language.json").readText(Charsets.UTF_8),
            )
            assertTrue(legal.title.isNotBlank())
            assertTrue(legal.hub.developers.isNotBlank())
            assertTrue(legal.documents.community.sections.isNotEmpty())
            assertTrue(legal.documents.terms.sections.isNotEmpty())
            assertTrue(legal.documents.offer.sections.isNotEmpty())
            assertTrue(legal.documents.personal.paragraphs.isNotEmpty())
            assertTrue(legal.documents.offer.requisitesNumber == legal.documents.offer.sections.size + 1)
            legal.documents.community.requisites.forEach { requisite ->
                assertTrue(requisite.label.isNotBlank())
                assertTrue(requisite.value.isNotBlank())
            }

            val gameDocs = json.decodeFromString(
                ListSerializer(GameDocSection.serializer()),
                assetFile("game_docs_$language.json").readText(Charsets.UTF_8),
            )
            assertTrue(gameDocs.size >= 10)
            assertTrue(gameDocs.all { it.id.isNotBlank() && it.title.isNotBlank() })
            assertTrue(gameDocs.any { section -> section.blocks.any { it.kind == "code" && it.code.isNotBlank() } })
            assertTrue(gameDocs.any { section -> section.blocks.any { it.kind == "table" && it.head.isNotEmpty() } })
            assertFalse(gameDocs.any { section -> section.blocks.any { it.kind.isBlank() } })
        }
    }

    private fun assetFile(name: String): File {
        val candidates = listOf(
            File("src/main/assets/legal/$name"),
            File("app/src/main/assets/legal/$name"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Asset $name not found in ${candidates.map { it.absolutePath }}")
    }
}
