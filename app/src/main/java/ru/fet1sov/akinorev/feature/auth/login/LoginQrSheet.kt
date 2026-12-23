package ru.fet1sov.akinorev.feature.auth.login

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.feature.menu.QrLoginScanner
import ru.fet1sov.akinorev.ui.auth.AuthErrorBanner
import ru.fet1sov.akinorev.ui.auth.AuthPrimaryButton
import ru.fet1sov.akinorev.ui.auth.AuthBorderlessButton
import ru.fet1sov.akinorev.ui.components.ModalSheet
import ru.fet1sov.akinorev.ui.components.ModalSheetTitle
import ru.fet1sov.akinorev.ui.components.StyledName
import ru.fet1sov.akinorev.ui.components.UserAvatar
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import ru.fet1sov.akinorev.ui.theme.ErrorRed

@Composable
internal fun LoginQrSheet(
    qr: LoginQrUiState,
    palette: NavigationPalette,
    onDismiss: () -> Unit,
    onTokenDetected: (String) -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    if (qr.stage == LoginQrStage.Closed) return
    ModalSheet(onDismissRequest = onDismiss) {
        when (qr.stage) {
            LoginQrStage.Scan -> LoginQrScanPane(
                qr = qr,
                palette = palette,
                onTokenDetected = onTokenDetected,
                onCancel = onReject,
            )

            LoginQrStage.Confirm -> LoginQrConfirmPane(
                qr = qr,
                palette = palette,
                onApprove = onApprove,
                onReject = onReject,
            )

            LoginQrStage.Closed -> Unit
        }
    }
}

@Composable
private fun LoginQrScanPane(
    qr: LoginQrUiState,
    palette: NavigationPalette,
    onTokenDetected: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        permissionDenied = !granted
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasCameraPermission =
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
    }

    ModalSheetTitle(text = stringResource(R.string.menu_qr_scan_title))
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = stringResource(R.string.menu_qr_scan_hint),
        color = palette.textMuted,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    )

    if (hasCameraPermission) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            key(qr.error, qr.isLoading) {
                QrLoginScanner(onTokenDetected = onTokenDetected)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp)
                    .border(2.dp, Color.White.copy(alpha = 0.8f), RoundedCornerShape(12.dp)),
            )
            if (qr.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.dp,
                        color = palette.accent,
                    )
                }
            }
        }
    } else {
        if (permissionDenied) {
            Text(
                text = stringResource(R.string.menu_qr_camera_denied),
                color = ErrorRed,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 10.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            AuthBorderlessButton(
                text = stringResource(R.string.menu_qr_camera_open_settings),
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        },
                    )
                },
            )
        }
        AuthBorderlessButton(
            text = stringResource(R.string.menu_qr_scan),
            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
        )
    }

    qr.error?.let { error ->
        Box(modifier = Modifier.padding(top = 10.dp)) {
            AuthErrorBanner(message = loginQrErrorText(error))
        }
    }

    Spacer(modifier = Modifier.height(10.dp))
    AuthBorderlessButton(
        text = stringResource(R.string.menu_qr_cancel),
        onClick = onCancel,
    )
}

@Composable
private fun LoginQrConfirmPane(
    qr: LoginQrUiState,
    palette: NavigationPalette,
    onApprove: () -> Unit,
    onReject: () -> Unit,
) {
    val session = qr.session
    val isLink = session?.isLink == true
    val user = session?.user

    ModalSheetTitle(
        text = stringResource(
            if (isLink) R.string.menu_qr_link_confirm_title else R.string.menu_qr_confirm_title,
        ),
    )
    if (isLink) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.auth_qr_confirm_heading, user?.username ?: "—"),
            color = palette.textPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
    }
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = stringResource(
            if (isLink) R.string.menu_qr_link_confirm_description else R.string.menu_qr_confirm_description,
        ),
        color = palette.textMuted,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    )

    if (user != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(palette.screen)
                .border(1.dp, palette.barBorder, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UserAvatar(
                avatar = user.avatar,
                userId = user.id,
                username = user.username,
                size = 32.dp,
                isSubscribed = user.isSubscribed,
                showSubscriptionBadge = false,
                shape = CircleShape,
            )
            Spacer(modifier = Modifier.width(10.dp))
            StyledName(
                text = user.username,
                nameColor = if (user.isSubscribed) user.nameColor else "",
                nameAnimation = if (user.isSubscribed) user.nameAnimation else "",
                fallbackColor = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }

    if (session != null) {
        val ipLabel = stringResource(R.string.menu_qr_confirm_ip)
        val timeLabel = stringResource(R.string.menu_qr_confirm_time)
        Text(
            text = "$ipLabel: ${session.ip.ifBlank { "—" }}\n" +
                "$timeLabel: ${session.createdAt.ifBlank { "—" }}",
            color = palette.textMuted,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 12.dp),
        )
    }

    qr.error?.let { error ->
        Box(modifier = Modifier.padding(top = 12.dp)) {
            AuthErrorBanner(message = loginQrErrorText(error))
        }
    }

    Spacer(modifier = Modifier.height(18.dp))
    AuthPrimaryButton(
        text = stringResource(
            if (isLink) R.string.menu_qr_link_confirm_approve else R.string.menu_qr_confirm_approve,
        ),
        onClick = onApprove,
        enabled = !qr.isLoading,
        isLoading = qr.isLoading,
    )
    Spacer(modifier = Modifier.height(8.dp))
    AuthBorderlessButton(
        text = stringResource(R.string.menu_qr_confirm_cancel),
        onClick = onReject,
        enabled = !qr.isLoading,
    )
}

@Composable
private fun loginQrErrorText(error: LoginQrError): String = when (error) {
    LoginQrError.Invalid -> stringResource(R.string.menu_qr_invalid)
    LoginQrError.Expired -> stringResource(R.string.menu_qr_expired)
    LoginQrError.Used -> stringResource(R.string.menu_qr_used)
    LoginQrError.NotFound -> stringResource(R.string.menu_qr_not_found)
    LoginQrError.LoginRequired -> stringResource(R.string.menu_qr_login_required)
    LoginQrError.InspectFailed -> stringResource(R.string.menu_qr_inspect_failed)
    LoginQrError.ApproveFailed -> stringResource(R.string.menu_qr_confirm_failed)
    LoginQrError.LinkFailed -> stringResource(R.string.menu_qr_link_failed)
}
