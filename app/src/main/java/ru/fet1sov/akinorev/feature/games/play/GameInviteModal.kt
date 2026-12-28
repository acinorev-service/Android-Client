package ru.fet1sov.akinorev.feature.games.play

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.fet1sov.akinorev.LoginActivity
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.ui.components.ModalSheet
import ru.fet1sov.akinorev.ui.components.ModalSheetTitle
import ru.fet1sov.akinorev.ui.components.UCheckbox
import ru.fet1sov.akinorev.ui.components.UserAvatar
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette

@Composable
internal fun GameInviteModal(
    roomCode: String,
    inviteLink: String,
    state: GameInviteUiState,
    palette: NavigationPalette,
    onQueryChange: (String) -> Unit,
    onToggleConversation: (String) -> Unit,
    onToggleFoundUser: (InviteFoundUserUi) -> Unit,
    onCopy: () -> Unit,
    onSend: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    ModalSheet(
        onDismissRequest = onDismiss,
        dismissEnabled = !state.isSending,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ModalSheetTitle(text = stringResource(R.string.play_invite_title))
        Text(
            text = stringResource(R.string.play_invite_hint),
            color = palette.textMuted,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )

        if (roomCode.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.subtleSurface)
                    .border(1.dp, palette.barBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.play_room).uppercase(),
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = roomCode,
                        color = palette.textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                    )
                }
                Surface(
                    onClick = onCopy,
                    enabled = inviteLink.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    color = palette.idleContent,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(
                            if (state.isCopied) R.string.play_link_copied else R.string.play_copy_link,
                        ),
                        color = palette.bar,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    )
                }
            }
        } else {
            Text(
                text = stringResource(R.string.play_invite_room_required),
                color = palette.textMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }

        when {
            state.isAuthPending -> Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = palette.textPrimary,
                )
            }

            !state.isAuthenticated -> {
                Text(
                    text = stringResource(R.string.play_invite_auth_required),
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                Button(
                    onClick = {
                        context.startActivity(Intent(context, LoginActivity::class.java))
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.idleContent,
                        contentColor = palette.bar,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.auth_login_action),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            else -> {
                InviteSearchField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    placeholder = stringResource(R.string.play_invite_search_placeholder),
                    palette = palette,
                )

                InvitePeersList(
                    state = state,
                    palette = palette,
                    onToggleConversation = onToggleConversation,
                    onToggleFoundUser = onToggleFoundUser,
                )

                if (state.failed) {
                    Text(
                        text = stringResource(R.string.play_invite_failed),
                        color = InviteErrorColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Text(
                    text = stringResource(R.string.play_invite_live_hint),
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !state.isSending,
                    ) {
                        Text(
                            text = stringResource(R.string.play_invite_cancel),
                            color = palette.textMuted,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Button(
                        onClick = onSend,
                        enabled = state.selected.isNotEmpty() && !state.isSending,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.idleContent,
                            contentColor = palette.bar,
                        ),
                    ) {
                        Text(
                            text = stringResource(
                                if (state.isSending) R.string.play_invite_sending
                                else R.string.play_invite_send,
                            ),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InvitePeersList(
    state: GameInviteUiState,
    palette: NavigationPalette,
    onToggleConversation: (String) -> Unit,
    onToggleFoundUser: (InviteFoundUserUi) -> Unit,
) {
    val normalizedQuery = state.query.trim().lowercase()
    val conversations = remember(state.conversations, normalizedQuery) {
        if (normalizedQuery.isEmpty()) {
            state.conversations
        } else {
            state.conversations.filter { it.username.lowercase().contains(normalizedQuery) }
        }
    }
    val found = if (normalizedQuery.length >= InviteSearchMinQuery) state.found else emptyList()
    val selectedIds = remember(state.selected) { state.selected.mapTo(HashSet()) { it.id } }
    val selectedNames = remember(state.selected) {
        state.selected.mapTo(HashSet()) { it.username.lowercase() }
    }
    val shape = RoundedCornerShape(14.dp)

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .height(InviteListHeight)
            .clip(shape)
            .border(1.dp, palette.barBorder, shape),
    ) {
        if (conversations.isEmpty() && found.isEmpty() && !state.isSearching && !state.isLoadingConversations) {
            item(key = "invite-empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.play_invite_empty),
                        color = palette.textMuted,
                        fontSize = 13.sp,
                    )
                }
            }
        }

        items(conversations, key = { "conv-${it.id}" }) { peer ->
            val selected = peer.id in selectedIds
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (selected) palette.subtleSurface else Color.Transparent)
                    .clickable { onToggleConversation(peer.id) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                UserAvatar(
                    avatar = peer.avatar,
                    userId = peer.userId,
                    username = peer.username,
                    size = 36.dp,
                    shape = CircleShape,
                )
                Text(
                    text = peer.username,
                    color = palette.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (selected) {
                    UCheckbox(
                        checked = true,
                        onCheckedChange = { onToggleConversation(peer.id) },
                    )
                }
            }
        }

        if (state.isSearching) {
            item(key = "invite-searching") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.play_invite_searching),
                        color = palette.textMuted,
                        fontSize = 13.sp,
                    )
                }
            }
        }

        items(found, key = { "user-${it.key}" }) { user ->
            val selected = user.username.lowercase() in selectedNames
            val adding = state.addingUserKey == user.key
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(if (selected) palette.subtleSurface else Color.Transparent)
                    .clickable(enabled = !adding) { onToggleFoundUser(user) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                UserAvatar(
                    avatar = user.avatar,
                    userId = user.id,
                    username = user.username,
                    size = 36.dp,
                    shape = CircleShape,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.username,
                        color = palette.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (user.bio.isNotBlank()) {
                        Text(
                            text = user.bio,
                            color = palette.textMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (adding) {
                    Text(
                        text = stringResource(R.string.play_invite_adding),
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                } else if (selected) {
                    UCheckbox(
                        checked = true,
                        onCheckedChange = { onToggleFoundUser(user) },
                    )
                }
            }
        }
    }
}

@Composable
private fun InviteSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    palette: NavigationPalette,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.subtleSurface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (value.isEmpty()) {
            Text(text = placeholder, color = palette.textMuted, fontSize = 14.sp)
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = palette.textPrimary, fontSize = 14.sp),
            cursorBrush = SolidColor(palette.textPrimary),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private val InviteErrorColor = Color(0xFFEF4444)
private val InviteListHeight = 260.dp
private const val InviteSearchMinQuery = 2
