package ru.fet1sov.akinorev.feature.messages.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.ui.components.RemoteImage
import ru.fet1sov.akinorev.ui.components.resolveMediaUrl

/**
 * Карточка приглашения в игру — как GameInviteCard.vue в веб-клиенте:
 * игра, комната и кнопка присоединения либо отметка об истечении срока.
 */
@Composable
internal fun GameInviteCard(
    invite: GameInviteUi,
    isOwn: Boolean,
    contentColor: Color,
    senderPlaying: String,
    presenceKnown: Boolean,
    onJoin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(InviteClockMillis)
            now = System.currentTimeMillis()
        }
    }

    val gracePassed = now - invite.createdAtMillis >= GameInviteGraceMillis
    val ttlExpired = isGameInviteExpired(invite.createdAtMillis, now)
    val senderGone = !isOwn && presenceKnown && gracePassed &&
        (senderPlaying.isBlank() || (invite.gameTitle.isNotBlank() && senderPlaying != invite.gameTitle))
    val expired = ttlExpired || senderGone

    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .widthIn(max = 240.dp)
            .clip(shape)
            .background(contentColor.copy(alpha = 0.10f))
            .border(1.dp, contentColor.copy(alpha = 0.22f), shape)
            .padding(10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(contentColor.copy(alpha = 0.12f)),
            ) {
                if (invite.iconUrl.isNotBlank()) {
                    RemoteImage(
                        url = resolveMediaUrl(invite.iconUrl),
                        contentDescription = null,
                        modifier = Modifier.size(44.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = invite.gameTitle.ifBlank { stringResource(R.string.messages_invite_game_fallback) },
                    color = contentColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = stringResource(R.string.messages_invite_room, invite.room),
                    color = contentColor.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (expired) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(contentColor.copy(alpha = 0.10f))
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.messages_invite_expired),
                    color = contentColor.copy(alpha = 0.6f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(InviteAccent)
                    .clickable(onClick = onJoin)
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.messages_invite_join),
                    color = Color(0xFFECFDF5),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}

private val InviteAccent = Color(0xFF0EA800)
private const val InviteClockMillis = 30_000L
