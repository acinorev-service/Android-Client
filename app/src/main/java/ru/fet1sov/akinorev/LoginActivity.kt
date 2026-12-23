package ru.fet1sov.akinorev

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.awaitCancellation
import ru.fet1sov.akinorev.feature.auth.login.LoginScreen
import ru.fet1sov.akinorev.feature.auth.login.LoginViewModel
import ru.fet1sov.akinorev.feature.update.UpdateDialog
import ru.fet1sov.akinorev.feature.update.UpdateViewModel
import ru.fet1sov.akinorev.ui.splash.SplashScreen
import ru.fet1sov.akinorev.ui.system.AppLocale
import ru.fet1sov.akinorev.ui.system.applyAcinorevEdgeToEdge
import ru.fet1sov.akinorev.ui.theme.AcinorevAppTheme

class LoginActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        val settings = (newBase.applicationContext as AcinorevApplication).container.appSettingsRepository
        super.attachBaseContext(AppLocale.wrap(newBase, settings.settings.value.language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyAcinorevEdgeToEdge()

        val container = (application as AcinorevApplication).container

        setContent {
            AcinorevAppTheme(settingsRepository = container.appSettingsRepository) {
                val viewModel: LoginViewModel = viewModel(factory = LoginViewModel.Factory)
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val updateViewModel: UpdateViewModel = viewModel(factory = UpdateViewModel.Factory)
                val updateState by updateViewModel.state.collectAsStateWithLifecycle()
                val lifecycleOwner = LocalLifecycleOwner.current
                var splashDone by rememberSaveable { mutableStateOf(false) }

                LaunchedEffect(uiState.isAuthenticated, splashDone, uiState.isRestoring, uiState.isServerUnavailable) {
                    if (uiState.isAuthenticated && splashDone && !uiState.isRestoring && !uiState.isServerUnavailable) {
                        openNavigation()
                    }
                }

                LaunchedEffect(lifecycleOwner, splashDone, uiState.isAuthenticated, updateViewModel) {
                    if (!splashDone || uiState.isAuthenticated) return@LaunchedEffect
                    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                        updateViewModel.checkForUpdates(manual = false)
                        awaitCancellation()
                    }
                }

                Crossfade(
                    targetState = splashDone,
                    animationSpec = tween(durationMillis = SplashFadeMillis),
                    label = "splash",
                ) { done ->
                    if (done) {
                        LoginScreen(
                            uiState = uiState,
                            onUsernameChange = viewModel::onUsernameChange,
                            onPasswordChange = viewModel::onPasswordChange,
                            onTogglePasswordVisibility = viewModel::onTogglePasswordVisibility,
                            onSubmit = viewModel::onSubmit,
                            onNavigateToRegister = ::openRegister,
                            onOpenQrLogin = viewModel::openQrLogin,
                            onCloseQrLogin = viewModel::closeQrLogin,
                            onQrTokenDetected = viewModel::inspectQr,
                            onApproveQrLogin = viewModel::approveQr,
                            onRejectQrLogin = viewModel::rejectQr,
                        )
                    } else {
                        SplashScreen(
                            onFinished = { splashDone = true },
                            isWaiting = uiState.isInitializing || uiState.isRestoring || uiState.isServerUnavailable,
                            errorText = if (uiState.isServerUnavailable) {
                                stringResource(R.string.splash_server_unavailable)
                            } else {
                                null
                            },
                        )
                    }
                }

                if (splashDone && !uiState.isAuthenticated) {
                    UpdateDialog(
                        state = updateState,
                        onDismiss = updateViewModel::dismiss,
                        onUpdate = updateViewModel::startUpdate,
                        onOpenPermissionSettings = updateViewModel::openInstallPermissionSettings,
                    )
                }
            }
        }
    }

    private fun openRegister() {
        startActivity(Intent(this, RegisterActivity::class.java))
    }

    private fun openNavigation() {
        startActivity(
            Intent(this, NavigationActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            },
        )
        finish()
    }
}

private const val SplashFadeMillis = 320
