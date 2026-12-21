package ru.fet1sov.akinorev.feature.legal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.BuildConfig
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.LegalBlock
import ru.fet1sov.akinorev.model.LegalContent
import ru.fet1sov.akinorev.model.LegalDocumentContent
import ru.fet1sov.akinorev.model.LegalParagraph
import ru.fet1sov.akinorev.model.LegalRequisite
import ru.fet1sov.akinorev.model.LegalSection
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationBarContentPadding
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import ru.fet1sov.akinorev.ui.navigation.navigationPalette

enum class LegalDocumentType(val slug: String) {
    Community("community"),
    Terms("terms"),
    Personal("personal"),
    Offer("offer");

    companion object {
        fun fromSlug(slug: String): LegalDocumentType =
            entries.firstOrNull { it.slug.equals(slug, ignoreCase = true) } ?: Community
    }
}

@Composable
fun LegalHubScreen(
    onOpenDocuments: () -> Unit,
    onOpenDevelopers: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LegalViewModel,
) {
    LegalContentHost(viewModel = viewModel, modifier = modifier) { content, palette ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            LegalPageHeader(
                title = stringResource(R.string.legal_info_title),
                subtitle = content.hub.description,
                palette = palette,
            )

            Spacer(modifier = Modifier.height(24.dp))

            LegalCard(
                title = content.hub.developers,
                description = content.hub.developersDescription,
                icon = AppIconKind.File,
                palette = palette,
                onClick = onOpenDevelopers,
            )

            Spacer(modifier = Modifier.height(12.dp))

            LegalCard(
                title = content.hub.documents,
                description = content.hub.documentsDescription,
                icon = AppIconKind.Lock,
                palette = palette,
                onClick = onOpenDocuments,
            )

            Spacer(modifier = Modifier.height(32.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, palette.barBorder.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "${legalTypeLabel(content)} ${BuildConfig.LEGAL_NAME}",
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
                Text(
                    text = "${content.legalInfo.tinn} ${BuildConfig.LEGAL_TINN}",
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }

            Spacer(modifier = Modifier.height(NavigationBarContentPadding))
        }
    }
}

@Composable
fun LegalDocumentsScreen(
    onBack: () -> Unit,
    onOpenDocument: (LegalDocumentType) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LegalViewModel,
) {
    LegalContentHost(viewModel = viewModel, modifier = modifier) { content, palette ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            LegalBackLink(
                label = stringResource(R.string.legal_info_title),
                palette = palette,
                onClick = onBack,
            )

            Spacer(modifier = Modifier.height(18.dp))
            LegalPageHeader(
                title = content.title,
                subtitle = content.description,
                palette = palette,
            )

            Spacer(modifier = Modifier.height(24.dp))

            LegalCard(
                title = content.list.community,
                description = content.cards.community,
                icon = AppIconKind.Community,
                palette = palette,
                onClick = { onOpenDocument(LegalDocumentType.Community) },
            )
            Spacer(modifier = Modifier.height(12.dp))
            LegalCard(
                title = content.list.terms,
                description = content.cards.terms,
                icon = AppIconKind.File,
                palette = palette,
                onClick = { onOpenDocument(LegalDocumentType.Terms) },
            )
            Spacer(modifier = Modifier.height(12.dp))
            LegalCard(
                title = content.list.personal,
                description = content.cards.personal,
                icon = AppIconKind.Lock,
                palette = palette,
                onClick = { onOpenDocument(LegalDocumentType.Personal) },
            )
            Spacer(modifier = Modifier.height(12.dp))
            LegalCard(
                title = content.list.offer,
                description = content.cards.offer,
                icon = AppIconKind.Pencil,
                palette = palette,
                onClick = { onOpenDocument(LegalDocumentType.Offer) },
            )

            Spacer(modifier = Modifier.height(NavigationBarContentPadding))
        }
    }
}

@Composable
fun LegalDocumentScreen(
    type: LegalDocumentType,
    onBack: () -> Unit,
    onOpenCommunity: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LegalViewModel,
) {
    LegalContentHost(viewModel = viewModel, modifier = modifier) { content, palette ->
        val document = content.document(type)
        val listState = rememberLazyListState()
        val scope = rememberCoroutineScope()
        val uriHandler = LocalUriHandler.current
        val openHref: (String) -> Unit = { href ->
            when {
                href == "/legal/community" -> onOpenCommunity()
                href.startsWith("/") -> runCatching {
                    uriHandler.openUri(BuildConfig.SITE_URL.trimEnd('/') + href)
                }

                else -> runCatching { uriHandler.openUri(href) }
            }
        }

        val hasContents = document.contents.isNotBlank() && document.sections.isNotEmpty()
        val sectionsStart = if (hasContents) 3 else 2
        val requisitesIndex = sectionsStart + document.sections.size + document.paragraphs.size

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 8.dp,
                bottom = NavigationBarContentPadding,
            ),
        ) {
            item(key = "legal-back-top") {
                LegalBackLink(
                    label = document.back,
                    palette = palette,
                    onClick = onBack,
                )
            }

            item(key = "legal-header") {
                Spacer(modifier = Modifier.height(18.dp))
                LegalPageHeader(
                    title = document.title,
                    subtitle = document.subtitle,
                    palette = palette,
                )
            }

            if (hasContents) {
                item(key = "legal-contents") {
                    val entries = buildList {
                        document.sections.forEachIndexed { index, section ->
                            add(
                                ContentsEntry(
                                    number = index + 1,
                                    label = section.title,
                                    onClick = {
                                        scope.launch {
                                            listState.animateScrollToItem(sectionsStart + index)
                                        }
                                    },
                                ),
                            )
                        }
                        if (type == LegalDocumentType.Offer && document.requisites.isNotEmpty()) {
                            add(
                                ContentsEntry(
                                    number = document.requisitesNumber ?: (document.sections.size + 1),
                                    label = document.requisitesTitle,
                                    onClick = {
                                        scope.launch {
                                            listState.animateScrollToItem(requisitesIndex)
                                        }
                                    },
                                ),
                            )
                        }
                    }
                    LegalContentsBox(
                        label = document.contents,
                        entries = entries,
                        palette = palette,
                    )
                }
            }

            itemsIndexed(
                items = document.sections,
                key = { index, _ -> "legal-section-$index" },
            ) { index, section ->
                LegalSectionView(
                    index = index,
                    section = section,
                    palette = palette,
                )
            }

            itemsIndexed(
                items = document.paragraphs,
                key = { index, _ -> "legal-paragraph-$index" },
            ) { index, paragraph ->
                LegalParagraphView(
                    index = index,
                    paragraph = paragraph,
                    palette = palette,
                )
            }

            if (document.requisites.isNotEmpty()) {
                item(key = "legal-requisites") {
                    RequisitesBlock(
                        document = document,
                        palette = palette,
                        onOpenHref = openHref,
                    )
                }
            }

            item(key = "legal-footer") {
                LegalFooter(
                    label = document.back,
                    palette = palette,
                    onBack = onBack,
                )
            }
        }
    }
}

@Composable
internal fun LegalContentHost(
    viewModel: LegalViewModel,
    modifier: Modifier = Modifier,
    content: @Composable (LegalContent, NavigationPalette) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = navigationPalette()
    val language = LocalConfiguration.current.locales[0].language

    LaunchedEffect(language) { viewModel.load(language) }

    val content = uiState.content
    when {
        content != null -> Box(modifier = modifier.fillMaxSize()) {
            content(content, palette)
        }

        uiState.isError -> LegalMessage(
            message = stringResource(R.string.legal_load_failed),
            action = stringResource(R.string.legal_retry),
            palette = palette,
            onAction = { viewModel.retry(language) },
            modifier = modifier,
        )

        else -> Column(
            modifier = modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator(color = palette.accent)
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.legal_loading),
                color = palette.textMuted,
                fontSize = 14.sp,
            )
        }
    }
}

@Composable
internal fun LegalMessage(
    message: String,
    action: String,
    palette: NavigationPalette,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = message,
            color = palette.textMuted,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Surface(
            onClick = onAction,
            shape = RoundedCornerShape(10.dp),
            color = palette.idleContent,
        ) {
            Text(
                text = action,
                color = palette.bar,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
internal fun LegalBackLink(
    label: String,
    palette: NavigationPalette,
    onClick: () -> Unit,
) {
    Text(
        text = "← $label",
        color = palette.textMuted,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
    )
}

@Composable
internal fun LegalPageHeader(
    title: String,
    subtitle: String,
    palette: NavigationPalette,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 30.sp,
            fontWeight = FontWeight.Black,
            lineHeight = 34.sp,
        )
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                color = palette.textMuted,
                fontSize = 16.sp,
                lineHeight = 23.sp,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.barBorder.copy(alpha = 0.5f)),
        )
    }
}

@Composable
internal fun LegalCard(
    title: String,
    description: String,
    icon: AppIconKind,
    palette: NavigationPalette,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, palette.barBorder.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.barBorder.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        kind = icon,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    text = "→",
                    color = palette.textMuted,
                    fontSize = 18.sp,
                )
            }
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 21.sp,
            )
            Text(
                text = description,
                color = palette.textMuted,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        }
    }
}

internal data class ContentsEntry(
    val number: Int,
    val label: String,
    val onClick: () -> Unit,
)

@Composable
internal fun LegalContentsBox(
    label: String,
    entries: List<ContentsEntry>,
    palette: NavigationPalette,
) {
    if (label.isBlank()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(palette.bar)
            .border(1.dp, palette.barBorder.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .padding(18.dp),
    ) {
        Text(
            text = label.uppercase(),
            color = palette.textMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            entries.forEach { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = entry.onClick)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = "${entry.number}.",
                        color = palette.textMuted,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.width(22.dp),
                    )
                    Text(
                        text = entry.label,
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
internal fun LegalSectionView(
    index: Int,
    section: LegalSection,
    palette: NavigationPalette,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 32.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = "${index + 1}.",
                color = palette.textMuted,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 25.sp,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = section.title,
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 25.sp,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            section.blocks.forEach { block ->
                LegalBlockView(block = block, palette = palette)
            }
        }
    }
}

@Composable
private fun LegalBlockView(
    block: LegalBlock,
    palette: NavigationPalette,
) {
    val heading = block.heading
    val term = block.term
    val lead = block.lead
    val items = block.items
    val text = block.text

    when {
        !heading.isNullOrBlank() -> Text(
            text = heading,
            color = palette.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 21.sp,
            modifier = Modifier.padding(top = 6.dp),
        )

        !term.isNullOrBlank() -> Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(term) }
                append(" — ${block.definition.orEmpty()}")
            },
            color = palette.textPrimary,
            fontSize = 15.sp,
            lineHeight = 23.sp,
        )

        !lead.isNullOrBlank() -> Text(
            text = lead,
            color = palette.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 23.sp,
        )

        !items.isNullOrEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { item ->
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = "•",
                        color = palette.textMuted,
                        fontSize = 15.sp,
                        lineHeight = 23.sp,
                        modifier = Modifier.width(16.dp),
                    )
                    Text(
                        text = item,
                        color = palette.textPrimary,
                        fontSize = 15.sp,
                        lineHeight = 23.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        !text.isNullOrBlank() -> Text(
            text = text,
            color = palette.textPrimary,
            fontSize = 15.sp,
            lineHeight = 23.sp,
        )
    }
}

@Composable
private fun LegalParagraphView(
    index: Int,
    paragraph: LegalParagraph,
    palette: NavigationPalette,
) {
    Text(
        text = paragraph.text,
        color = palette.textPrimary,
        fontSize = 15.sp,
        lineHeight = 23.sp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (index == 0) 24.dp else 14.dp),
    )
}

@Composable
private fun RequisitesBlock(
    document: LegalDocumentContent,
    palette: NavigationPalette,
    onOpenHref: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 32.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            document.requisitesNumber?.let { number ->
                Text(
                    text = "$number.",
                    color = palette.textMuted,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 25.sp,
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                text = document.requisitesTitle,
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 25.sp,
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, palette.barBorder.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            document.requisites.forEach { requisite ->
                RequisiteRow(
                    requisite = requisite,
                    palette = palette,
                    onOpenHref = onOpenHref,
                )
            }
        }
    }
}

@Composable
private fun RequisiteRow(
    requisite: LegalRequisite,
    palette: NavigationPalette,
    onOpenHref: (String) -> Unit,
) {
    val hasLink = !requisite.href.isNullOrBlank()
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = requisite.label,
            color = palette.textMuted,
            fontSize = 14.sp,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = requisite.value,
            color = palette.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textDecoration = if (hasLink) TextDecoration.Underline else null,
            modifier = if (hasLink) {
                Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onOpenHref(requisite.href.orEmpty()) }
            } else {
                Modifier
            },
        )
    }
}

@Composable
internal fun LegalFooter(
    label: String,
    palette: NavigationPalette,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 36.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(palette.barBorder.copy(alpha = 0.5f)),
        )
        Spacer(modifier = Modifier.height(18.dp))
        LegalBackLink(label = label, palette = palette, onClick = onBack)
        Spacer(modifier = Modifier.height(16.dp))
    }
}

private fun LegalContent.document(type: LegalDocumentType): LegalDocumentContent = when (type) {
    LegalDocumentType.Community -> documents.community
    LegalDocumentType.Terms -> documents.terms
    LegalDocumentType.Personal -> documents.personal
    LegalDocumentType.Offer -> documents.offer
}

private fun legalTypeLabel(content: LegalContent): String = when (BuildConfig.LEGAL_TYPE.lowercase()) {
    "selfemployed" -> content.legalInfo.selfemployed
    "individual-entrepreneur" -> content.legalInfo.individualEntrepreneur
    "ltd" -> content.legalInfo.ltd
    else -> BuildConfig.LEGAL_TYPE
}
