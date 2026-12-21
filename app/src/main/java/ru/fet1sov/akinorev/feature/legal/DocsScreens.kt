package ru.fet1sov.akinorev.feature.legal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.fet1sov.akinorev.BuildConfig
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.DocsGamesContent
import ru.fet1sov.akinorev.model.GameDocBlock
import ru.fet1sov.akinorev.model.GameDocSection
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationBarContentPadding
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import ru.fet1sov.akinorev.ui.theme.ErrorRed

@Composable
fun DevelopersHubScreen(
    onBack: () -> Unit,
    onOpenApi: () -> Unit,
    onOpenGames: () -> Unit,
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
                title = content.hub.developers,
                subtitle = content.hub.developersDescription,
                palette = palette,
            )

            Spacer(modifier = Modifier.height(24.dp))

            LegalCard(
                title = content.hub.api,
                description = content.hub.apiDescription,
                icon = AppIconKind.Globe,
                palette = palette,
                onClick = onOpenApi,
            )
            Spacer(modifier = Modifier.height(12.dp))
            LegalCard(
                title = content.hub.sdk,
                description = content.hub.sdkDescription,
                icon = AppIconKind.File,
                palette = palette,
                onClick = onOpenGames,
            )

            Spacer(modifier = Modifier.height(NavigationBarContentPadding))
        }
    }
}

@Composable
fun DevelopersApiScreen(
    onBack: () -> Unit,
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
                label = content.hub.developers,
                palette = palette,
                onClick = onBack,
            )

            Spacer(modifier = Modifier.height(18.dp))
            LegalPageHeader(
                title = content.hub.api,
                subtitle = content.hub.apiDescription,
                palette = palette,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp)
                    .border(2.dp, palette.barBorder.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                    .padding(15.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier.size(128.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        kind = AppIconKind.Wrench,
                        tint = palette.accent,
                        modifier = Modifier.size(64.dp),
                    )
                }
                Text(
                    text = content.underConstruction.title,
                    color = palette.textPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = content.underConstruction.description,
                    color = palette.textMuted,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(NavigationBarContentPadding))
        }
    }
}

@Composable
fun DevelopersGamesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LegalViewModel,
) {
    LegalContentHost(viewModel = viewModel, modifier = modifier) { content, palette ->
        val docs = content.docsGames
        val sections = content.gameDocs
        val listState = rememberLazyListState()
        val scope = rememberCoroutineScope()
        val uriHandler = LocalUriHandler.current
        val openHref: (String) -> Unit = { href ->
            val url = if (href.startsWith("/")) {
                BuildConfig.SITE_URL.trimEnd('/') + href
            } else {
                href
            }
            runCatching { uriHandler.openUri(url) }
        }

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
            item(key = "docs-back") {
                LegalBackLink(
                    label = content.hub.developers,
                    palette = palette,
                    onClick = onBack,
                )
            }

            item(key = "docs-header") {
                Spacer(modifier = Modifier.height(18.dp))
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (docs.eyebrow.isNotBlank()) {
                        Text(
                            text = docs.eyebrow.uppercase(),
                            color = palette.textMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    Text(
                        text = docs.title,
                        color = palette.textPrimary,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 34.sp,
                    )
                    if (docs.lead.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        DocText(
                            text = docs.lead,
                            palette = palette,
                            fontSize = 16.sp,
                            lineHeight = 24.sp,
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

            item(key = "docs-contents") {
                val entries = sections.mapIndexed { index, section ->
                    ContentsEntry(
                        number = index + 1,
                        label = section.title,
                        onClick = {
                            scope.launch {
                                listState.animateScrollToItem(DocsSectionsStart + index)
                            }
                        },
                    )
                }
                LegalContentsBox(
                    label = docs.contents,
                    entries = entries,
                    palette = palette,
                )
            }

            itemsIndexed(
                items = sections,
                key = { _, section -> "docs-section-${section.id}" },
            ) { index, section ->
                GameDocSectionView(
                    index = index,
                    section = section,
                    docs = docs,
                    palette = palette,
                    onOpenHref = openHref,
                )
            }

            item(key = "docs-footer") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(40.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(palette.barBorder.copy(alpha = 0.5f)),
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    DocText(
                        text = docs.footer,
                        palette = palette,
                        color = palette.textMuted,
                        fontSize = 14.sp,
                        lineHeight = 22.sp,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun GameDocSectionView(
    index: Int,
    section: GameDocSection,
    docs: DocsGamesContent,
    palette: NavigationPalette,
    onOpenHref: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (index > 0) {
            Spacer(modifier = Modifier.height(28.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(palette.barBorder.copy(alpha = 0.5f)),
            )
            Spacer(modifier = Modifier.height(28.dp))
        } else {
            Spacer(modifier = Modifier.height(28.dp))
        }
        Text(
            text = section.title,
            color = palette.textPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            lineHeight = 27.sp,
        )
        section.blocks.forEach { block ->
            GameDocBlockView(
                block = block,
                docs = docs,
                palette = palette,
                onOpenHref = onOpenHref,
            )
        }
    }
}

@Composable
private fun GameDocBlockView(
    block: GameDocBlock,
    docs: DocsGamesContent,
    palette: NavigationPalette,
    onOpenHref: (String) -> Unit,
) {
    when (block.kind) {
        "h3" -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val icon = block.icon
            if (!icon.isNullOrBlank()) {
                AppIcon(
                    kind = if (icon == "unity") AppIconKind.Joystick else AppIconKind.Wrench,
                    tint = palette.textPrimary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = block.text,
                color = palette.textPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 22.sp,
                modifier = Modifier.weight(1f),
            )
        }

        "p" -> DocText(
            text = block.text,
            palette = palette,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
        )

        "list" -> Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            block.items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = "•",
                        color = palette.textMuted,
                        fontSize = 15.sp,
                        lineHeight = 23.sp,
                        modifier = Modifier.width(18.dp),
                    )
                    DocText(
                        text = item,
                        palette = palette,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        "note" -> GameNote(
            text = block.text,
            warn = block.tone == "warn",
            palette = palette,
        )

        "footnote" -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
        ) {
            Text(
                text = "* ",
                color = ErrorRed,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
            DocText(
                text = block.text,
                palette = palette,
                color = ErrorRed,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                modifier = Modifier.weight(1f),
            )
        }

        "links" -> Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            block.links.forEach { link ->
                Surface(
                    onClick = { onOpenHref(link.href) },
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.4f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "↓",
                            color = palette.accent,
                            fontSize = 14.sp,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = link.label,
                            color = palette.accent,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        "code" -> GameCodeBlock(
            code = block.code,
            copyLabel = docs.copy,
            copiedLabel = docs.copied,
            palette = palette,
        )

        "table" -> GameDocTable(
            block = block,
            palette = palette,
        )
    }
}

@Composable
private fun GameNote(
    text: String,
    warn: Boolean,
    palette: NavigationPalette,
) {
    val accent = if (warn) WarningColor else palette.accent
    val background = if (warn) WarningColor.copy(alpha = 0.1f) else palette.bar
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(12.dp))
            .background(background),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(accent),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            DocText(
                text = text,
                palette = palette,
                fontSize = 14.sp,
                lineHeight = 21.sp,
            )
        }
    }
}

@Composable
private fun GameCodeBlock(
    code: String,
    copyLabel: String,
    copiedLabel: String,
    palette: NavigationPalette,
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(CopyFeedbackMillis)
            copied = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.bar)
            .border(1.dp, palette.barBorder.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 8.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            Surface(
                onClick = {
                    copyText(context, "game-doc-code", code)
                    copied = true
                },
                shape = RoundedCornerShape(8.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, palette.barBorder),
            ) {
                Text(
                    text = if (copied) copiedLabel else copyLabel,
                    color = palette.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 14.dp),
        ) {
            Text(
                text = code,
                color = palette.textPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun GameDocTable(
    block: GameDocBlock,
    palette: NavigationPalette,
) {
    val borderColor = palette.barBorder.copy(alpha = 0.5f)
    val widths = tableColumnWidths(block.head.size)
    val totalWidth = widths.fold(0.dp) { sum, width -> sum + width }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .horizontalScroll(rememberScrollState()),
    ) {
        Column(
            modifier = Modifier
                .width(totalWidth)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, borderColor, RoundedCornerShape(12.dp)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.barBorder.copy(alpha = 0.25f)),
            ) {
                block.head.forEachIndexed { index, cell ->
                    TableCell(
                        text = cell,
                        width = widths.getOrElse(index) { DefaultTableColumnWidth },
                        header = true,
                        palette = palette,
                    )
                }
            }
            block.rows.forEach { row ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(borderColor),
                )
                Row(modifier = Modifier.fillMaxWidth()) {
                    row.forEachIndexed { index, cell ->
                        TableCell(
                            text = cell,
                            width = widths.getOrElse(index) { DefaultTableColumnWidth },
                            header = false,
                            palette = palette,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TableCell(
    text: String,
    width: Dp,
    header: Boolean,
    palette: NavigationPalette,
) {
    if (header) {
        Text(
            text = text,
            color = palette.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 20.sp,
            modifier = Modifier
                .width(width)
                .padding(horizontal = 12.dp, vertical = 9.dp),
        )
    } else {
        DocText(
            text = text,
            palette = palette,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            modifier = Modifier
                .width(width)
                .padding(horizontal = 12.dp, vertical = 9.dp),
        )
    }
}

@Composable
internal fun DocText(
    text: String,
    palette: NavigationPalette,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = 15.sp,
    lineHeight: TextUnit = 23.sp,
    fontWeight: FontWeight? = null,
) {
    val parts = remember(text) {
        text.split('`')
            .mapIndexed { index, part -> DocPart(text = part, code = index % 2 == 1) }
            .filter { it.text.isNotEmpty() }
    }
    Text(
        text = buildAnnotatedString {
            parts.forEach { part ->
                if (part.code) {
                    withStyle(
                        SpanStyle(
                            fontFamily = FontFamily.Monospace,
                            background = palette.barBorder.copy(alpha = 0.45f),
                        ),
                    ) {
                        append(part.text)
                    }
                } else {
                    append(part.text)
                }
            }
        },
        color = if (color == Color.Unspecified) palette.textPrimary else color,
        fontSize = fontSize,
        lineHeight = lineHeight,
        fontWeight = fontWeight,
        modifier = modifier,
    )
}

private data class DocPart(
    val text: String,
    val code: Boolean,
)

private fun tableColumnWidths(columns: Int): List<Dp> = when (columns) {
    2 -> listOf(150.dp, 230.dp)
    3 -> listOf(120.dp, 170.dp, 190.dp)
    else -> List(columns) { DefaultTableColumnWidth }
}

private fun copyText(context: Context, label: String, value: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText(label, value))
}

private val WarningColor = Color(0xFFEAB308)
private val DefaultTableColumnWidth = 150.dp
private const val CopyFeedbackMillis = 1_500L
private const val DocsSectionsStart = 3
