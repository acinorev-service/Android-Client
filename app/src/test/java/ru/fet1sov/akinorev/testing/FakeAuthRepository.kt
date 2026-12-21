package ru.fet1sov.akinorev.testing

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.AuthUser
import ru.fet1sov.akinorev.model.KeyCustody
import ru.fet1sov.akinorev.model.QrSession
import ru.fet1sov.akinorev.model.QrSessionMode

class FakeAuthRepository(
    initial: SessionState = SessionState.Guest,
) : AuthRepository {
    private val mutableSession = MutableStateFlow(initial)
    override val session: StateFlow<SessionState> = mutableSession.asStateFlow()

    var updateProfileCalls: Int = 0
        private set
    var lastUpdateUsername: String? = null
    var lastUpdateBio: String? = null
    var lastUpdateAvatar: String? = null
    var lastUpdateNameColor: String? = null
    var lastUpdateNameAnimation: String? = null
    var lastUpdateLinks: List<String>? = null
    var updateProfileResult: AuthResult<AuthUser>? = null

    override suspend fun restoreSession(): AuthResult<Unit> = AuthResult.Success(Unit)

    override suspend fun login(username: String, password: String): AuthResult<AuthUser> =
        AuthResult.Failure(AuthError.Unexpected)

    override suspend fun register(username: String, email: String, password: String): AuthResult<AuthUser> =
        AuthResult.Failure(AuthError.Unexpected)

    override suspend fun refreshTokens(): AuthResult<Unit> = AuthResult.Failure(AuthError.Unexpected)

    var fetchProfileResult: AuthResult<AuthUser>? = null
    var onFetchProfile: (suspend () -> AuthResult<AuthUser>)? = null

    override suspend fun fetchProfile(): AuthResult<AuthUser> {
        val result = onFetchProfile?.invoke() ?: fetchProfileResult
            ?: return AuthResult.Failure(AuthError.Unexpected)
        if (result is AuthResult.Success) {
            mutableSession.value = SessionState.Authorized(result.value)
        }
        return result
    }

    override suspend fun updateLocale(locale: String): AuthResult<Unit> =
        AuthResult.Failure(AuthError.Unexpected)

    override suspend fun updateProfile(
        bio: String?,
        username: String?,
        avatar: String?,
        dhPubKey: String?,
        nameColor: String?,
        nameAnimation: String?,
        links: List<String>?,
    ): AuthResult<AuthUser> {
        updateProfileCalls += 1
        lastUpdateUsername = username
        lastUpdateBio = bio
        lastUpdateAvatar = avatar
        lastUpdateNameColor = nameColor
        lastUpdateNameAnimation = nameAnimation
        lastUpdateLinks = links

        updateProfileResult?.let { return it }

        val current = (mutableSession.value as? SessionState.Authorized)?.user
            ?: return AuthResult.Failure(AuthError.Unexpected)
        val updated = current.copy(
            username = username ?: current.username,
            bio = bio ?: current.bio,
            avatar = avatar ?: current.avatar,
            nameColor = nameColor ?: current.nameColor,
            nameAnimation = nameAnimation ?: current.nameAnimation,
            links = links ?: current.links,
        )
        mutableSession.value = SessionState.Authorized(updated)
        return AuthResult.Success(updated)
    }

    var updateProfileSettingsResult: AuthResult<AuthUser>? = null
    var lastUpdateCurrency: String? = null

    override suspend fun updateProfileSettings(
        currency: String?,
        showOnline: Boolean?,
        autoAcceptMessageRequests: Boolean?,
        allowGroupInvites: Boolean?,
    ): AuthResult<AuthUser> {
        lastUpdateCurrency = currency
        updateProfileSettingsResult?.let { return it }
        val current = (mutableSession.value as? SessionState.Authorized)?.user
            ?: return AuthResult.Failure(AuthError.Unexpected)
        val updated = current.copy(
            currency = currency ?: current.currency,
            showOnline = showOnline ?: current.showOnline,
            autoAcceptMessageRequests = autoAcceptMessageRequests ?: current.autoAcceptMessageRequests,
            allowGroupInvites = allowGroupInvites ?: current.allowGroupInvites,
        )
        mutableSession.value = SessionState.Authorized(updated)
        return AuthResult.Success(updated)
    }

    override suspend fun fetchKeyCustody(): AuthResult<KeyCustody> =
        AuthResult.Failure(AuthError.Unexpected)

    override suspend fun depositKeyCustody(privateKey: String, dhPubKey: String): AuthResult<KeyCustody> =
        AuthResult.Failure(AuthError.Unexpected)

    override suspend fun logout() {
        mutableSession.value = SessionState.Guest
    }

    var inspectQrResult: AuthResult<QrSession>? = null
    var approveQrResult: AuthResult<QrSession>? = null
    var rejectQrResult: AuthResult<Unit>? = null
    var linkQrResult: AuthResult<AuthUser>? = null

    override suspend fun inspectQrLogin(token: String): AuthResult<QrSession> =
        inspectQrResult ?: AuthResult.Success(
            QrSession(token = token, mode = QrSessionMode.Login),
        )

    override suspend fun approveQrLogin(token: String): AuthResult<QrSession> =
        approveQrResult ?: AuthResult.Success(
            QrSession(token = token, mode = QrSessionMode.Login),
        )

    override suspend fun rejectQrLogin(token: String): AuthResult<Unit> =
        rejectQrResult ?: AuthResult.Success(Unit)

    override suspend fun linkQrLogin(token: String): AuthResult<AuthUser> =
        linkQrResult ?: AuthResult.Failure(AuthError.Unexpected)
}

fun authorizedUser(
    id: String = "user-1",
    username: String = "fet1sov",
    bio: String = "",
    avatar: String = "",
    isSubscribed: Boolean = false,
    nameColor: String = "",
    nameAnimation: String = "",
    links: List<String> = emptyList(),
    wallet: Double = 0.0,
    currency: String = "RUB",
): AuthUser = AuthUser(
    id = id,
    username = username,
    email = "$username@example.com",
    bio = bio,
    wallet = wallet,
    avatar = avatar,
    dhPubKey = "",
    isSubscribed = isSubscribed,
    subscriptionExpiresAt = null,
    nameColor = nameColor,
    nameAnimation = nameAnimation,
    locale = "ru",
    createdAt = "2026-01-01T00:00:00Z",
    links = links,
    currency = currency,
)

fun authorizedSession(user: AuthUser = authorizedUser()): SessionState =
    SessionState.Authorized(user)
