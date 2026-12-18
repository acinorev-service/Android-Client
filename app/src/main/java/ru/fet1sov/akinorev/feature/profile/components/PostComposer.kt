package ru.fet1sov.akinorev.feature.profile.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.fet1sov.akinorev.AcinorevApplication
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.data.community.MaxPostImages
import ru.fet1sov.akinorev.feature.messages.chat.EmojiInputField
import ru.fet1sov.akinorev.feature.profile.ComposerImageUi
import ru.fet1sov.akinorev.ui.components.LocalImage
import ru.fet1sov.akinorev.ui.components.RemoteImage
import ru.fet1sov.akinorev.ui.components.resolveMediaUrl
import ru.fet1sov.akinorev.ui.format.findEmojiNames
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.navigationPalette

@Composable
fun PostComposer(
    text: String,
    placeholder: String,
    images: List<ComposerImageUi>,
    onTextChange: (String) -> Unit,
    onImagesPicked: (List<String>) -> Unit,
    onRemoveImage: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
    onEmojiClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val palette = navigationPalette()
    val context = LocalContext.current
    val emojiRepository = remember(context) {
        (context.applicationContext as? AcinorevApplication)?.container?.emojisRepository
    }
    val emojiNames = remember(text) { findEmojiNames(text) }
    var emojiUrls by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(emojiNames, emojiRepository) {
        val missing = emojiNames.filterNot { it in emojiUrls }
        if (emojiRepository == null || missing.isEmpty()) return@LaunchedEffect
        val resolved = emojiRepository.resolveUrls(missing)
        if (resolved.isNotEmpty()) {
            emojiUrls = emojiUrls + resolved
        }
    }
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(MaxPostImages),
    ) { uris ->
        if (uris.isNotEmpty()) onImagesPicked(uris.map(Uri::toString))
    }
    val fieldMinHeight = if (compact) 64.dp else 110.dp
    val fieldFontSize = if (compact) 13.sp else 15.sp
    val fieldLineHeight = if (compact) 19.sp else 22.sp
    val actionSize = if (compact) 32.dp else 38.dp
    val actionIconSize = if (compact) 16.dp else 18.dp

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (images.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(images, key = { it.id }) { image ->
                    ComposerThumbnail(
                        image = image,
                        enabled = enabled,
                        onRemove = { onRemoveImage(image.id) },
                    )
                }
            }
        }

        EmojiInputField(
            text = text,
            emojiUrls = emojiUrls,
            textStyle = TextStyle(
                color = if (enabled) palette.textPrimary else palette.textMuted,
                fontSize = fieldFontSize,
                lineHeight = fieldLineHeight,
            ),
            containerColor = palette.bar,
            cursorColor = if (enabled) palette.textPrimary else palette.textMuted,
            placeholderColor = palette.textMuted,
            placeholder = placeholder,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            borderColor = palette.barBorder,
            minHeight = fieldMinHeight,
            maxHeight = if (compact) 130.dp else 220.dp,
            horizontalPadding = 16.dp,
            verticalPadding = 14.dp,
            enabled = enabled,
            onTextChange = onTextChange,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (onEmojiClick != null) {
                Surface(
                    onClick = onEmojiClick,
                    enabled = enabled,
                    shape = CircleShape,
                    color = palette.barBorder.copy(alpha = 0.25f),
                ) {
                    Box(
                        modifier = Modifier.size(actionSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        AppIcon(
                            kind = AppIconKind.Emojis,
                            tint = palette.textPrimary,
                            contentDescription = stringResource(R.string.emojis_title),
                            modifier = Modifier.size(actionIconSize),
                        )
                    }
                }
            }

            Surface(
                onClick = {
                    if (images.size < MaxPostImages) {
                        picker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    }
                },
                enabled = enabled && images.size < MaxPostImages,
                shape = CircleShape,
                color = palette.barBorder.copy(alpha = 0.25f),
            ) {
                Box(
                    modifier = Modifier.size(actionSize),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        kind = AppIconKind.Plus,
                        tint = palette.textPrimary,
                        contentDescription = stringResource(R.string.community_posts_attach_image),
                        modifier = Modifier.size(actionIconSize),
                    )
                }
            }

            actions()

            if (!compact) {
                Text(
                    text = stringResource(R.string.community_posts_markdown_hint),
                    color = palette.textMuted,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun ComposerThumbnail(
    image: ComposerImageUi,
    enabled: Boolean,
    onRemove: () -> Unit,
) {
    val palette = navigationPalette()
    Box(modifier = Modifier.size(80.dp)) {
        if (image.uri != null) {
            LocalImage(
                uri = image.uri,
                contentDescription = null,
                modifier = Modifier
                    .size(80.dp)
                    .background(palette.barBorder.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                shape = RoundedCornerShape(12.dp),
                contentScale = ContentScale.Crop,
            )
        } else {
            RemoteImage(
                url = resolveMediaUrl(image.url.orEmpty()),
                contentDescription = null,
                modifier = Modifier.size(80.dp),
                shape = RoundedCornerShape(12.dp),
                contentScale = ContentScale.Crop,
            )
        }

        if (enabled) {
            Surface(
                onClick = onRemove,
                shape = CircleShape,
                color = palette.idleContent,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp),
            ) {
                Box(
                    modifier = Modifier.size(22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        kind = AppIconKind.Cross,
                        tint = palette.bar,
                        contentDescription = stringResource(R.string.community_posts_remove_image),
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
    }
}
