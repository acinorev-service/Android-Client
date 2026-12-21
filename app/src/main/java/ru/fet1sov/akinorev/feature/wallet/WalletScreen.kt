package ru.fet1sov.akinorev.feature.wallet

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.fet1sov.akinorev.R
import ru.fet1sov.akinorev.model.AppCurrency
import ru.fet1sov.akinorev.model.PaymentLaunch
import ru.fet1sov.akinorev.ui.components.SkeletonBlock
import ru.fet1sov.akinorev.ui.components.UnauthorizedAccess
import ru.fet1sov.akinorev.ui.format.convertFromRubles
import ru.fet1sov.akinorev.ui.format.convertToRubles
import ru.fet1sov.akinorev.ui.format.formatCurrencyAmount
import ru.fet1sov.akinorev.ui.format.formatRate
import ru.fet1sov.akinorev.ui.format.maxTopUpAmount
import ru.fet1sov.akinorev.ui.format.minTopUpAmount
import ru.fet1sov.akinorev.ui.format.parseAmountInput
import ru.fet1sov.akinorev.ui.format.quickTopUpAmounts
import ru.fet1sov.akinorev.ui.icons.AppIcon
import ru.fet1sov.akinorev.ui.icons.AppIconKind
import ru.fet1sov.akinorev.ui.navigation.NavigationPalette
import ru.fet1sov.akinorev.ui.navigation.navigationPalette
import ru.fet1sov.akinorev.ui.theme.ErrorRed
import kotlin.math.abs

private val WalletGreen = Color(0xFF0EA800)
private val WalletHeroText = Color(0xFFECFDF5)
private val WalletGreenDark = Color(0xFF0C8F00)

@Composable
fun WalletScreen(
    onBack: () -> Unit,
    onOpenPayment: (PaymentLaunch) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: WalletViewModel = viewModel(factory = WalletViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = navigationPalette()

    LaunchedEffect(uiState.payment) {
        val payment = uiState.payment ?: return@LaunchedEffect
        onOpenPayment(payment)
        viewModel.onPaymentLaunched()
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        ) {
            WalletHeader(palette = palette, onBack = onBack)

            when {
                uiState.isAuthPending -> WalletSkeleton(palette = palette)

                !uiState.isAuthenticated -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    UnauthorizedAccess(
                        title = stringResource(R.string.wallet_auth_title),
                        description = stringResource(R.string.wallet_auth_description),
                        buttonLabel = stringResource(R.string.wallet_auth_button),
                        icon = AppIconKind.Wallet,
                        onAction = {},
                        hideButton = true,
                    )
                }

                else -> WalletContent(
                    uiState = uiState,
                    palette = palette,
                    viewModel = viewModel,
                )
            }
        }
    }
}

@Composable
private fun WalletHeader(
    palette: NavigationPalette,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onBack,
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
                    contentDescription = stringResource(R.string.acy_back),
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = stringResource(R.string.wallet_title),
            color = palette.textPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black,
            lineHeight = 26.sp,
        )
    }
}

@Composable
private fun WalletSkeleton(palette: NavigationPalette) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SkeletonBlock(
            height = 190.dp,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
        )
        SkeletonBlock(
            height = 320.dp,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WalletContent(
    uiState: WalletUiState,
    palette: NavigationPalette,
    viewModel: WalletViewModel,
    modifier: Modifier = Modifier,
) {
    val currency = uiState.currency
    val parsedAmount = parseAmountInput(uiState.amountInput)
    val rubAmount = convertToRubles(parsedAmount, currency)
    val balanceLabel = formatCurrencyAmount(
        value = convertFromRubles(uiState.balanceRub, currency),
        currency = currency,
        precise = true,
    )
    val quickAmounts = quickTopUpAmounts(currency)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        WalletHero(
            balanceLabel = balanceLabel,
            currency = currency,
        )

        if (uiState.showSuccess) {
            WalletSuccessBanner(
                palette = palette,
                isRefreshing = uiState.isRefreshingBalance,
            )
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = palette.bar,
            border = BorderStroke(1.dp, palette.barBorder.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(R.string.wallet_amount),
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, palette.barBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = currency.symbol,
                        color = WalletGreen,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    BasicTextField(
                        value = uiState.amountInput,
                        onValueChange = viewModel::onAmountChange,
                        textStyle = TextStyle(
                            color = palette.textPrimary,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        cursorBrush = SolidColor(WalletGreen),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (uiState.amountInput.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.wallet_amount_placeholder),
                                    color = palette.textMuted.copy(alpha = 0.6f),
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Black,
                                )
                            }
                            inner()
                        },
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = currency.code,
                        color = WalletGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = stringResource(
                        R.string.wallet_min_hint,
                        formatCurrencyAmount(minTopUpAmount(currency), currency),
                    ),
                    color = palette.textMuted,
                    fontSize = 12.sp,
                )

                Spacer(modifier = Modifier.height(12.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    quickAmounts.forEach { value ->
                        val selected = abs(parsedAmount - value) < 1e-9
                        Surface(
                            onClick = { viewModel.selectQuickAmount(value) },
                            shape = RoundedCornerShape(50),
                            color = if (selected) WalletGreen else WalletGreen.copy(alpha = 0.08f),
                            border = BorderStroke(
                                1.dp,
                                if (selected) WalletGreen else WalletGreen.copy(alpha = 0.35f),
                            ),
                        ) {
                            Text(
                                text = formatCurrencyAmount(value, currency),
                                color = if (selected) WalletHeroText else WalletGreen,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = stringResource(R.string.wallet_currency_title),
                    color = palette.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.wallet_currency_description),
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )

                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AppCurrency.entries.forEach { item ->
                        val selected = item == currency
                        Surface(
                            onClick = { viewModel.selectCurrency(item) },
                            enabled = !uiState.isSavingCurrency,
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) WalletGreen.copy(alpha = 0.1f) else Color.Transparent,
                            border = BorderStroke(
                                1.dp,
                                if (selected) WalletGreen else palette.barBorder,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = item.code,
                                    color = if (selected) WalletGreen else palette.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.4.sp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = item.symbol,
                                    color = if (selected) WalletGreen else palette.textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(WalletGreen.copy(alpha = 0.06f))
                        .border(1.dp, WalletGreen.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                ) {
                    SummaryRow(
                        palette = palette,
                        label = stringResource(R.string.wallet_summary_credit),
                        value = formatCurrencyAmount(parsedAmount, currency),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    SummaryRow(
                        palette = palette,
                        label = stringResource(R.string.wallet_summary_pay),
                        value = formatCurrencyAmount(rubAmount, AppCurrency.Rub, precise = true),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            R.string.wallet_rate,
                            currency.code,
                            formatRate(currency),
                        ),
                        color = palette.textMuted,
                        fontSize = 11.sp,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = viewModel::submit,
                    enabled = !uiState.isSubmitting,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WalletGreen,
                        contentColor = WalletHeroText,
                        disabledContainerColor = WalletGreenDark.copy(alpha = 0.7f),
                        disabledContentColor = WalletHeroText,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                ) {
                    if (uiState.isSubmitting) {
                        CircularProgressIndicator(
                            color = WalletHeroText,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = stringResource(
                            if (uiState.isSubmitting) R.string.wallet_processing else R.string.wallet_submit,
                        ),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }

                uiState.error?.let { error ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = walletErrorMessage(error, currency),
                        color = ErrorRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.wallet_note),
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun WalletHero(
    balanceLabel: String,
    currency: AppCurrency,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF042A00), Color(0xFF0A5C00), Color(0xFF0EA800)),
                ),
            )
            .border(1.dp, Color(0x595ED93F), RoundedCornerShape(22.dp))
            .padding(horizontal = 24.dp, vertical = 30.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.wallet_title).uppercase(),
                color = WalletHeroText.copy(alpha = 0.72f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.8.sp,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = balanceLabel,
                color = WalletHeroText,
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 44.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.wallet_balance_hint, currency.code),
                color = WalletHeroText.copy(alpha = 0.72f),
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun WalletSuccessBanner(
    palette: NavigationPalette,
    isRefreshing: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(WalletGreen.copy(alpha = 0.1f))
            .border(1.dp, WalletGreen.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = WalletGreenDark,
            modifier = Modifier.size(38.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                AppIcon(
                    kind = AppIconKind.Check,
                    tint = WalletHeroText,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.wallet_success_title),
                color = palette.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(
                    if (isRefreshing) R.string.wallet_success_refreshing else R.string.wallet_success_description,
                ),
                color = palette.textMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
    }
}

@Composable
private fun SummaryRow(
    palette: NavigationPalette,
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = palette.textPrimary,
            fontSize = 14.sp,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            color = palette.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun walletErrorMessage(error: WalletError, currency: AppCurrency): String = when (error) {
    WalletError.Empty -> stringResource(R.string.wallet_error_empty)
    WalletError.Min -> stringResource(
        R.string.wallet_error_min,
        formatCurrencyAmount(minTopUpAmount(currency), currency),
    )
    WalletError.Max -> stringResource(
        R.string.wallet_error_max,
        formatCurrencyAmount(maxTopUpAmount(currency), currency),
    )
    WalletError.TooSmall -> stringResource(R.string.wallet_error_too_small)
    WalletError.TooLarge -> stringResource(R.string.wallet_error_too_large)
    WalletError.Currency -> stringResource(R.string.wallet_error_currency)
    WalletError.Unavailable -> stringResource(R.string.wallet_error_unavailable)
    WalletError.Auth -> stringResource(R.string.wallet_error_auth)
    WalletError.Generic -> stringResource(R.string.wallet_error_generic)
    WalletError.SaveCurrency -> stringResource(R.string.wallet_error_save_currency)
}
