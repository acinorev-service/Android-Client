package ru.fet1sov.akinorev.feature.payments

import android.graphics.Color
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.PaymentKind
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import ru.fet1sov.akinorev.ui.theme.ErrorRed

private val PaymentGreen = ComposeColor(0xFF0EA800)

@Composable
fun PaymentScreen(
    paymentId: String,
    confirmationUrl: String,
    kind: PaymentKind,
    onClose: (paid: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PaymentViewModel = viewModel(factory = PaymentViewModel.factory(paymentId)),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = navigationPalette()
    val title = when (kind) {
        PaymentKind.Crystal -> stringResource(R.string.payment_title_crystal)
        PaymentKind.WalletTopUp -> stringResource(R.string.payment_title_topup)
    }

    val finish: () -> Unit = {
        when (uiState.phase) {
            PaymentWebViewPhase.Succeeded, PaymentWebViewPhase.Pending -> onClose(true)
            PaymentWebViewPhase.Canceled, PaymentWebViewPhase.Paying, PaymentWebViewPhase.Verifying -> onClose(false)
        }
    }

    BackHandler { finish() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.screen),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = finish,
                shape = CircleShape,
                color = palette.barBorder.copy(alpha = 0.35f),
            ) {
                Box(
                    modifier = Modifier.size(36.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AppIcon(
                        kind = AppIconKind.ArrowLeft,
                        tint = palette.textPrimary,
                        contentDescription = stringResource(R.string.payment_close),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(androidx.compose.ui.graphics.Color.White),
        ) {
            PaymentWebView(
                url = confirmationUrl,
                reloadKey = uiState.reloadKey,
                modifier = Modifier.fillMaxSize(),
                onReturnToApp = viewModel::onReturnToApp,
                onPageStarted = viewModel::onPageStarted,
                onPageFinished = viewModel::onPageFinished,
                onError = viewModel::onPageError,
            )

            if (uiState.phase == PaymentWebViewPhase.Paying && uiState.isPageLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = PaymentGreen)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.payment_loading),
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                        )
                    }
                }
            }

            if (uiState.phase == PaymentWebViewPhase.Paying && uiState.hasPageError) {
                PaymentStatusOverlay(
                    palette = palette,
                    title = stringResource(R.string.payment_load_error),
                    description = null,
                    primaryLabel = stringResource(R.string.payment_retry),
                    onPrimary = viewModel::retryPage,
                    secondaryLabel = stringResource(R.string.payment_close),
                    onSecondary = finish,
                    isError = true,
                )
            }

            if (uiState.phase == PaymentWebViewPhase.Verifying) {
                PaymentStatusOverlay(
                    palette = palette,
                    title = stringResource(R.string.payment_verifying_title),
                    description = stringResource(R.string.payment_verifying_description),
                    isBusy = true,
                )
            }

            if (uiState.phase == PaymentWebViewPhase.Succeeded) {
                PaymentStatusOverlay(
                    palette = palette,
                    title = stringResource(R.string.payment_success_title),
                    description = stringResource(R.string.payment_success_description),
                    primaryLabel = stringResource(R.string.payment_done),
                    onPrimary = finish,
                    isSuccess = true,
                )
            }

            if (uiState.phase == PaymentWebViewPhase.Canceled) {
                PaymentStatusOverlay(
                    palette = palette,
                    title = stringResource(R.string.payment_canceled_title),
                    description = stringResource(R.string.payment_canceled_description),
                    primaryLabel = stringResource(R.string.payment_close),
                    onPrimary = finish,
                    isError = true,
                )
            }

            if (uiState.phase == PaymentWebViewPhase.Pending) {
                PaymentStatusOverlay(
                    palette = palette,
                    title = stringResource(R.string.payment_pending_title),
                    description = stringResource(R.string.payment_pending_description),
                    primaryLabel = stringResource(R.string.payment_done),
                    onPrimary = finish,
                    isSuccess = true,
                )
            }
        }
    }
}

@Composable
private fun PaymentStatusOverlay(
    palette: NavigationPalette,
    title: String,
    description: String?,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    isBusy: Boolean = false,
    isSuccess: Boolean = false,
    isError: Boolean = false,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.screen.copy(alpha = 0.94f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when {
                isBusy -> CircularProgressIndicator(color = PaymentGreen)
                isSuccess -> StatusBadge(color = PaymentGreen, icon = AppIconKind.Check)
                isError -> StatusBadge(color = ErrorRed, icon = AppIconKind.Close)
            }

            if (isBusy || isSuccess || isError) Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = title,
                color = palette.textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )

            if (!description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = description,
                    color = palette.textMuted,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                )
            }

            if (primaryLabel != null && onPrimary != null) {
                Spacer(modifier = Modifier.height(22.dp))
                Button(
                    onClick = onPrimary,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PaymentGreen,
                        contentColor = ComposeColor.White,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = primaryLabel,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                }
            }

            if (secondaryLabel != null && onSecondary != null) {
                TextButton(onClick = onSecondary) {
                    Text(
                        text = secondaryLabel,
                        color = palette.textMuted,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusBadge(
    color: ComposeColor,
    icon: AppIconKind,
) {
    Surface(
        shape = CircleShape,
        color = color,
    ) {
        Box(
            modifier = Modifier.size(52.dp),
            contentAlignment = Alignment.Center,
        ) {
            AppIcon(
                kind = icon,
                tint = ComposeColor.White,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
