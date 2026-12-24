package ru.fet1sov.akinorev.feature.menu

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.PaymentErrorKind
import ru.fet1sov.akinorev.model.PaymentLaunch
import ru.fet1sov.akinorev.ui.components.ModalSheet
import ru.fet1sov.akinorev.ui.components.ProfileHeader
import ru.fet1sov.akinorev.ui.components.SkeletonBlock
import ru.fet1sov.akinorev.ui.components.SubscriptionCard
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationBarContentPadding
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import ru.fet1sov.akinorev.ui.theme.ErrorRed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuScreen(
    onOpenEntry: (MenuEntry) -> Unit,
    onOpenProfile: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenPayment: (PaymentLaunch) -> Unit = {},
    viewModel: MenuViewModel = viewModel(factory = MenuViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = navigationPalette()

    var isSubscriptionSheetVisible by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.crystalPayment) {
        val payment = uiState.crystalPayment ?: return@LaunchedEffect
        onOpenPayment(payment)
        viewModel.onCrystalPaymentLaunched()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 30.dp),
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        ProfileHeader(
            profile = uiState.profile,
            isLoading = uiState.isAuthPending,
            onClick = { uiState.profile?.username?.let(onOpenProfile) },
        )

        Spacer(modifier = Modifier.height(24.dp))

        if (uiState.isAuthPending) {
            repeat(MenuSkeletonRows) { index ->
                MenuRowSkeleton(modifier = Modifier.padding(top = if (index == 0) 0.dp else 8.dp))
            }
        } else {
            if (uiState.isAuthenticated) {
                SubscriptionCard(
                    isSubscribed = uiState.profile?.isSubscribed == true,
                    expiry = uiState.subscriptionExpiry,
                    onClick = if (uiState.profile?.isSubscribed == true) {
                        null
                    } else {
                        { isSubscriptionSheetVisible = true }
                    },
                )
                Spacer(modifier = Modifier.height(8.dp))
                QrLoginRow(
                    palette = palette,
                    onClick = viewModel::openQrScanner,
                )
            }

            uiState.groups.forEach { group ->
                if (group.category != null) {
                    Text(
                        text = stringResource(group.category.titleRes).uppercase(),
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.2.sp,
                        modifier = Modifier.padding(top = 26.dp, bottom = 6.dp, start = 10.dp),
                    )
                } else if (uiState.isAuthenticated) {
                    Spacer(modifier = Modifier.height(12.dp))
                }

                group.entries.forEach { entry ->
                    MenuRow(
                        entry = entry,
                        palette = palette,
                        badge = if (entry == MenuEntry.Notifications) uiState.notificationUnread else 0,
                        onClick = { onOpenEntry(entry) },
                    )
                }
            }

            if (uiState.profile != null) {
                Spacer(modifier = Modifier.height(8.dp))
                LogoutRow(
                    isLoggingOut = uiState.isLoggingOut,
                    palette = palette,
                    onClick = viewModel::logout,
                )
            }
        }

        Spacer(modifier = Modifier.height(NavigationBarContentPadding))
    }

    if (isSubscriptionSheetVisible) {
        ModalSheet(
            onDismissRequest = {
                isSubscriptionSheetVisible = false
                viewModel.clearCrystalPaymentError()
            },
        ) {
                Text(
                    text = stringResource(R.string.subscription_title),
                    color = palette.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(
                        kind = AppIconKind.Diamond,
                        tint = CrystalGreen,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.subscription_name),
                        color = palette.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.subscription_price),
                        color = palette.textMuted,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                SubscriptionBenefit(
                    titleRes = R.string.subscription_benefit_badges_title,
                    descriptionRes = R.string.subscription_benefit_badges_description,
                    palette = palette,
                )
                SubscriptionBenefit(
                    titleRes = R.string.subscription_benefit_emojis_title,
                    descriptionRes = R.string.subscription_benefit_emojis_description,
                    palette = palette,
                )
                SubscriptionBenefit(
                    titleRes = R.string.subscription_benefit_profile_title,
                    descriptionRes = R.string.subscription_benefit_profile_description,
                    palette = palette,
                )
                SubscriptionBenefit(
                    titleRes = R.string.subscription_benefit_veronica_title,
                    descriptionRes = R.string.subscription_benefit_veronica_description,
                    palette = palette,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.subscription_note),
                    color = palette.textMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                uiState.crystalError?.let { error ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = crystalErrorMessage(error),
                        color = ErrorRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = viewModel::startCrystalPayment,
                    enabled = !uiState.isCreatingCrystalPayment,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrystalGreen,
                        contentColor = CrystalText,
                        disabledContainerColor = CrystalGreenDark.copy(alpha = 0.7f),
                        disabledContentColor = CrystalText,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    if (uiState.isCreatingCrystalPayment) {
                        CircularProgressIndicator(
                            color = CrystalText,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = stringResource(
                            if (uiState.isCreatingCrystalPayment) {
                                R.string.subscription_processing
                            } else {
                                R.string.subscription_subscribe
                            },
                        ),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

    if (uiState.qr.stage != QrStage.Closed) {
        QrLoginSheet(
            qr = uiState.qr,
            palette = palette,
            onDismiss = viewModel::closeQrScanner,
            onTokenDetected = viewModel::inspectQr,
            onApprove = viewModel::approveQr,
            onReject = viewModel::rejectQr,
            onLink = viewModel::linkQr,
        )
    }
}

private val CrystalGreen = Color(0xFF0EA800)
private val CrystalGreenDark = Color(0xFF0C8F00)
private val CrystalText = Color(0xFFECFDF5)
private val MenuBadgeColor = Color(0xFFEF4444)

@Composable
private fun SubscriptionBenefit(
    titleRes: Int,
    descriptionRes: Int,
    palette: NavigationPalette,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(modifier = Modifier.padding(top = 2.dp)) {
            AppIcon(
                kind = AppIconKind.Check,
                tint = CrystalGreen,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(titleRes),
                color = palette.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = stringResource(descriptionRes),
                color = palette.textMuted,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
private fun crystalErrorMessage(error: PaymentErrorKind): String = when (error) {
    PaymentErrorKind.Unavailable -> stringResource(R.string.subscription_payment_unavailable)
    PaymentErrorKind.Auth -> stringResource(R.string.subscription_payment_auth)
    else -> stringResource(R.string.subscription_payment_error)
}

@Composable
private fun QrLoginRow(
    palette: NavigationPalette,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(
                kind = AppIconKind.Qr,
                tint = palette.textPrimary,
                modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = stringResource(R.string.menu_qr_title),
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = stringResource(R.string.menu_qr_description),
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}

@Composable
private fun MenuRow(
    entry: MenuEntry,
    palette: NavigationPalette,
    badge: Int,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(
                kind = entry.icon,
                tint = palette.textPrimary,
                modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(entry.labelRes),
                color = palette.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            if (badge > 0) {
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 20.dp, minHeight = 20.dp)
                        .clip(CircleShape)
                        .background(MenuBadgeColor)
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (badge > 99) "99+" else badge.toString(),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun QrLoginSheet(
    qr: QrLoginUiState,
    palette: NavigationPalette,
    onDismiss: () -> Unit,
    onTokenDetected: (String) -> Unit,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onLink: () -> Unit,
) {
    ModalSheet(onDismissRequest = onDismiss) {
        when (qr.stage) {
            QrStage.Scan -> QrScanPane(
                qr = qr,
                palette = palette,
                onTokenDetected = onTokenDetected,
                onCancel = onDismiss,
            )

            QrStage.Confirm -> QrConfirmPane(
                qr = qr,
                palette = palette,
                onApprove = onApprove,
                onReject = onReject,
                onLink = onLink,
            )

            QrStage.Closed -> Unit
        }
    }
}

@Composable
private fun QrScanPane(
    qr: QrLoginUiState,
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

    MenuSheetTitle(stringResource(R.string.menu_qr_scan_title))
    MenuSheetDescription(stringResource(R.string.menu_qr_scan_hint))

    if (hasCameraPermission) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            QrLoginScanner(onTokenDetected = onTokenDetected)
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
            MenuActionButton(
                text = stringResource(R.string.menu_qr_camera_open_settings),
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        },
                    )
                },
                palette = palette,
            )
        }
        MenuActionButton(
            text = stringResource(R.string.menu_qr_scan),
            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            palette = palette,
        )
    }

    qr.error?.let { error ->
        Text(
            text = qrErrorText(error),
            color = ErrorRed,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 10.dp),
        )
    }

    MenuActionButton(
        text = stringResource(R.string.menu_qr_cancel),
        onClick = onCancel,
        palette = palette,
    )
}

@Composable
private fun QrConfirmPane(
    qr: QrLoginUiState,
    palette: NavigationPalette,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onLink: () -> Unit,
) {
    val session = qr.session
    val isLink = session?.isLink == true

    MenuSheetTitle(
        stringResource(
            if (isLink) R.string.menu_qr_link_confirm_title
            else R.string.menu_qr_confirm_title,
        ),
    )
    MenuSheetDescription(
        stringResource(
            if (isLink) R.string.menu_qr_link_confirm_description
            else R.string.menu_qr_confirm_description,
        ),
    )

    if (session != null) {
        val ip = session.ip.ifBlank { "—" }
        val created = session.createdAt.ifBlank { "—" }
        Text(
            text = stringResource(R.string.menu_qr_confirm_ip) + ": $ip\n" +
                stringResource(R.string.menu_qr_confirm_time) + ": $created",
            color = palette.textMuted,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(top = 12.dp),
        )
    }

    qr.error?.let { error ->
        Text(
            text = qrErrorText(error),
            color = ErrorRed,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 10.dp),
        )
    }

    MenuActionButton(
        text = stringResource(
            if (isLink) R.string.menu_qr_link_confirm_approve
            else R.string.menu_qr_confirm_approve,
        ),
        onClick = if (isLink) onLink else onApprove,
        palette = palette,
        enabled = !qr.isLoading,
        loading = qr.isLoading,
    )
    MenuActionButton(
        text = stringResource(R.string.menu_qr_confirm_cancel),
        onClick = onReject,
        palette = palette,
        enabled = !qr.isLoading,
    )
}

@Composable
private fun qrErrorText(error: QrLoginError): String = when (error) {
    QrLoginError.Invalid -> stringResource(R.string.menu_qr_invalid)
    QrLoginError.Expired -> stringResource(R.string.menu_qr_expired)
    QrLoginError.Used -> stringResource(R.string.menu_qr_used)
    QrLoginError.NotFound -> stringResource(R.string.menu_qr_not_found)
    QrLoginError.LoginRequired -> stringResource(R.string.menu_qr_login_required)
    QrLoginError.InspectFailed -> stringResource(R.string.menu_qr_inspect_failed)
    QrLoginError.ApproveFailed -> stringResource(R.string.menu_qr_confirm_failed)
    QrLoginError.RejectFailed -> stringResource(R.string.menu_qr_inspect_failed)
    QrLoginError.LinkFailed -> stringResource(R.string.menu_qr_link_failed)
}

@Composable
private fun MenuSheetTitle(text: String) {
    Text(
        text = text,
        color = navigationPalette().textPrimary,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun MenuSheetDescription(text: String) {
    Text(
        text = text,
        color = navigationPalette().textMuted,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        modifier = Modifier.padding(top = 2.dp),
    )
}

@Composable
private fun MenuActionButton(
    text: String,
    onClick: () -> Unit,
    palette: NavigationPalette,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    Surface(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(12.dp),
        color = palette.bar,
        border = BorderStroke(1.dp, palette.barBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = palette.accent,
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                text = text,
                color = if (enabled && !loading) palette.textPrimary else palette.textMuted,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun LogoutRow(
    isLoggingOut: Boolean,
    palette: NavigationPalette,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = !isLoggingOut,
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isLoggingOut) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = ErrorRed,
                )
                Spacer(modifier = Modifier.width(16.dp))
            } else {
                Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                    AppIcon(
                        kind = AppIconKind.Logout,
                        tint = ErrorRed,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = stringResource(R.string.menu_logout),
                color = ErrorRed,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun MenuRowSkeleton(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        SkeletonBlock(height = 28.dp, width = 28.dp, shape = RoundedCornerShape(percent = 50))
        Spacer(modifier = Modifier.width(8.dp))
        SkeletonBlock(height = 16.dp, width = 140.dp)
    }
}

private const val MenuSkeletonRows = 4
