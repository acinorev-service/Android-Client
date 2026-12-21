package ru.fet1sov.akinorev.model

import kotlinx.serialization.Serializable

@Serializable
data class LegalContent(
    val title: String = "",
    val description: String = "",
    val hub: LegalHub = LegalHub(),
    val cards: LegalCards = LegalCards(),
    val list: LegalList = LegalList(),
    val documents: LegalDocuments = LegalDocuments(),
    val docsGames: DocsGamesContent = DocsGamesContent(),
    val underConstruction: UnderConstructionContent = UnderConstructionContent(),
    val legalInfo: LegalInfoLabels = LegalInfoLabels(),
    val gameDocs: List<GameDocSection> = emptyList(),
)

@Serializable
data class LegalHub(
    val description: String = "",
    val developers: String = "",
    val developersDescription: String = "",
    val api: String = "",
    val apiDescription: String = "",
    val sdk: String = "",
    val sdkDescription: String = "",
    val documents: String = "",
    val documentsDescription: String = "",
)

@Serializable
data class LegalCards(
    val community: String = "",
    val terms: String = "",
    val personal: String = "",
    val offer: String = "",
)

@Serializable
data class LegalList(
    val community: String = "",
    val terms: String = "",
    val personal: String = "",
    val offer: String = "",
)

@Serializable
data class LegalDocuments(
    val community: LegalDocumentContent = LegalDocumentContent(),
    val terms: LegalDocumentContent = LegalDocumentContent(),
    val personal: LegalDocumentContent = LegalDocumentContent(),
    val offer: LegalDocumentContent = LegalDocumentContent(),
)

@Serializable
data class LegalDocumentContent(
    val title: String = "",
    val subtitle: String = "",
    val back: String = "",
    val contents: String = "",
    val requisitesTitle: String = "",
    val requisitesNumber: Int? = null,
    val requisites: List<LegalRequisite> = emptyList(),
    val sections: List<LegalSection> = emptyList(),
    val paragraphs: List<LegalParagraph> = emptyList(),
)

@Serializable
data class LegalRequisite(
    val label: String = "",
    val value: String = "",
    val href: String? = null,
)

@Serializable
data class LegalSection(
    val title: String = "",
    val blocks: List<LegalBlock> = emptyList(),
)

@Serializable
data class LegalBlock(
    val heading: String? = null,
    val term: String? = null,
    val definition: String? = null,
    val lead: String? = null,
    val text: String? = null,
    val items: List<String>? = null,
)

@Serializable
data class LegalParagraph(
    val text: String = "",
)

@Serializable
data class DocsGamesContent(
    val eyebrow: String = "",
    val title: String = "",
    val lead: String = "",
    val contents: String = "",
    val copy: String = "",
    val copied: String = "",
    val footer: String = "",
)

@Serializable
data class UnderConstructionContent(
    val title: String = "",
    val description: String = "",
)

@Serializable
data class LegalInfoLabels(
    val tinn: String = "",
    val ogrn: String = "",
    val selfemployed: String = "",
    val individualEntrepreneur: String = "",
    val ltd: String = "",
)

@Serializable
data class GameDocSection(
    val id: String = "",
    val title: String = "",
    val blocks: List<GameDocBlock> = emptyList(),
)

@Serializable
data class GameDocBlock(
    val kind: String = "",
    val text: String = "",
    val icon: String? = null,
    val tone: String? = null,
    val items: List<String> = emptyList(),
    val links: List<GameDocLink> = emptyList(),
    val code: String = "",
    val head: List<String> = emptyList(),
    val rows: List<List<String>> = emptyList(),
)

@Serializable
data class GameDocLink(
    val label: String = "",
    val href: String = "",
)
