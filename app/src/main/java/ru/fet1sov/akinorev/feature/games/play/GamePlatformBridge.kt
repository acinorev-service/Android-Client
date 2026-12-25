package ru.fet1sov.akinorev.feature.games.play

import android.webkit.JavascriptInterface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import ru.fet1sov.akinorev.data.auth.AuthRepository
import ru.fet1sov.akinorev.data.auth.SessionState
import ru.fet1sov.akinorev.data.play.GamePaymentData
import ru.fet1sov.akinorev.data.play.GamePlatformRepository
import ru.fet1sov.akinorev.data.play.GameSaveChange
import ru.fet1sov.akinorev.data.play.GameSavePushOutcome
import ru.fet1sov.akinorev.data.play.GameSavesSnapshot
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.AuthUser
import kotlin.math.roundToLong

class GamePlatformBridge(
    private val gameId: String,
    private val repository: GamePlatformRepository,
    private val authRepository: AuthRepository,
    private val scope: CoroutineScope,
    private val localeProvider: () -> String,
    private val roomProvider: () -> String,
    private val onPaymentRequest: (GamePaymentData) -> Unit = {},
    private val onPaymentProcessing: () -> Unit = {},
    private val onPaymentError: (String) -> Unit = {},
    private val onPaymentClosed: () -> Unit = {},
    private val onRoomState: (String, Boolean) -> Unit = { _, _ -> },
) {
    private val pendingChanges = LinkedHashMap<String, PendingChange>()
    private var changeSeq = 0L
    private var flushJob: Job? = null
    private var activePayment: ActivePayment? = null
    private var sender: ((String) -> Unit)? = null

    private data class PendingChange(
        val change: GameSaveChange,
        val seq: Long,
    )

    private data class ActivePayment(
        val request: GamePaymentData,
        var phase: PaymentPhase,
    )

    private enum class PaymentPhase {
        Confirm,
        Processing,
        Error,
    }

    fun attach(send: (String) -> Unit) {
        sender = send
    }

    fun detach() {
        sender = null
    }

    @JavascriptInterface
    fun postMessage(raw: String) {
        scope.launch { handle(raw) }
    }

    fun confirmPayment() {
        val active = activePayment ?: return
        if (active.phase != PaymentPhase.Confirm) return
        active.phase = PaymentPhase.Processing
        onPaymentProcessing()
        sendPayState(active.request, StatusProcessing)
        scope.launch {
            var result = repository.payFromWallet(gameId, active.request)
            if (result is AuthResult.Failure && result.error.isRetryable()) {
                result = repository.payFromWallet(gameId, active.request)
            }
            when (result) {
                is AuthResult.Success -> {
                    val paid = result.value
                    sendPayState(
                        request = active.request,
                        status = StatusPaid,
                        paymentId = paid.paymentId,
                        amountKopecks = paid.amountKopecks,
                        currency = paid.currency,
                        balanceKopecks = paid.balanceKopecks,
                    )
                    activePayment = null
                    onPaymentClosed()
                    scope.launch { authRepository.fetchProfile() }
                }

                is AuthResult.Failure -> {
                    val code = (result.error as? AuthError.Server)?.code
                        ?.takeIf { it.isNotBlank() }
                        ?: WalletPaymentFailedCode
                    sendPayState(active.request, StatusFailed, code = code)
                    active.phase = PaymentPhase.Error
                    onPaymentError(code)
                }
            }
        }
    }

    fun cancelPayment() {
        val active = activePayment
        if (active == null) {
            onPaymentClosed()
            return
        }
        if (active.phase == PaymentPhase.Processing) return
        if (active.phase == PaymentPhase.Confirm) {
            sendPayState(active.request, StatusCanceled)
        }
        activePayment = null
        onPaymentClosed()
    }

    fun dismissPayment() {
        cancelPayment()
    }

    private fun handle(raw: String) {
        val message = runCatching { BridgeJson.parseToJsonElement(raw) as? JsonObject }.getOrNull() ?: return
        val type = message.str("type") ?: return
        val game = message.str("game")
        if (!game.isNullOrBlank() && game != gameId) return
        when (type) {
            TypeSavesReady -> handleSavesReady()
            TypeAccountReady -> handleAccountReady()
            TypeSessionReady -> handleSessionReady()
            TypeWalletReady -> handleWalletReady()
            TypeRoomState -> handleRoomState(message)
            TypeSavesChanges -> handleSavesChanges(message)
            TypePayRequest -> handlePayRequest(message)
            TypePayCancel -> handlePayCancel(message)
        }
    }

    private fun handleSavesReady() {
        val locale = localeProvider()
        sendJson(
            buildJsonObject {
                put("type", "mt:saves:locale")
                put("game", gameId)
                put("locale", locale)
            },
        )
        sendJson(
            buildJsonObject {
                put("type", "mt:room:query")
                put("game", gameId)
            },
        )
        sendJson(
            buildJsonObject {
                put("type", "mt:saves:device")
                put("game", gameId)
                put("device", DeviceMobile)
            },
        )

        val user = currentUser()
        if (user == null) {
            sendJson(
                buildJsonObject {
                    put("type", "mt:saves:reset")
                    put("game", gameId)
                },
            )
            return
        }

        scope.launch {
            when (val result = repository.fetchSaves(gameId)) {
                is AuthResult.Success -> {
                    sendSavesInit(result.value, user, locale)
                    if (pendingChanges.isNotEmpty()) scheduleFlush()
                }

                is AuthResult.Failure -> {
                    sendJson(
                        buildJsonObject {
                            put("type", "mt:saves:error")
                            put("game", gameId)
                            put("code", "load_failed")
                        },
                    )
                }
            }
        }
    }

    private fun sendSavesInit(
        snapshot: GameSavesSnapshot,
        user: AuthUser,
        locale: String,
    ) {
        val saves = buildJsonObject {
            snapshot.saves.forEach { (key, entry) ->
                put(
                    key,
                    buildJsonObject {
                        put("value", entry.value)
                        put("value_type", entry.valueType)
                        put("rev", entry.rev)
                        put("deleted", entry.deleted)
                        put("sig", entry.sig)
                    },
                )
            }
        }
        sendJson(
            buildJsonObject {
                put("type", "mt:saves:init")
                put("game", gameId)
                put("user", user.id)
                put("locale", locale)
                put("device", DeviceMobile)
                put("public_key", snapshot.publicKey)
                put("rev", snapshot.rev)
                put("saves", saves)
            },
        )
    }

    private fun handleAccountReady() {
        val user = currentUser()
        if (user != null) {
            sendAccountInit(user)
            return
        }
        scope.launch {
            when (val result = authRepository.fetchProfile()) {
                is AuthResult.Success -> sendAccountInit(result.value)
                is AuthResult.Failure -> Unit
            }
        }
    }

    private fun sendAccountInit(user: AuthUser) {
        sendJson(
            buildJsonObject {
                put("type", "mt:account:init")
                put("game", gameId)
                put("user_id", user.id)
                put("nickname", user.username.ifBlank { user.displayName })
                put("avatar", user.avatar)
            },
        )
    }

    private fun handleSessionReady() {
        if (currentUser() == null) return
        scope.launch {
            when (val result = repository.fetchSession(gameId)) {
                is AuthResult.Success -> {
                    val session = result.value ?: return@launch
                    if (!session.available || session.url.isBlank()) return@launch
                    sendJson(
                        buildJsonObject {
                            put("type", "mt:session:init")
                            put("game", gameId)
                            put("url", session.url)
                            put("key", session.key)
                            val room = normalizeRoom(roomProvider())
                            if (room.isNotEmpty()) put("room", room)
                        },
                    )
                }

                is AuthResult.Failure -> Unit
            }
        }
    }

    private fun handleWalletReady() {
        val user = currentUser() ?: return
        sendJson(
            buildJsonObject {
                put("type", "mt:wallet:init")
                put("game", gameId)
                put("balance_kopecks", walletKopecks(user))
                put("currency", user.currency.ifBlank { DefaultCurrency })
            },
        )
    }

    private fun handleRoomState(message: JsonObject) {
        val room = normalizeRoom(message.str("room"))
        val active = message.bool("active") ?: room.isNotEmpty()
        onRoomState(room, active && room.isNotEmpty())
    }

    private fun handleSavesChanges(message: JsonObject) {
        val array = message["changes"] as? JsonArray ?: return
        val changes = array.mapNotNull { element -> (element as? JsonObject)?.toSaveChange() }
        if (changes.isEmpty()) return
        changes.forEach { change ->
            pendingChanges[change.key] = PendingChange(change, ++changeSeq)
        }
        scheduleFlush()
    }

    private fun scheduleFlush() {
        if (flushJob?.isActive == true) return
        flushJob = scope.launch {
            delay(SaveFlushDelayMs)
            flushChanges()
        }
    }

    private suspend fun flushChanges() {
        val sent = pendingChanges.toMap()
        if (sent.isEmpty()) return
        val changes = sent.values.map { it.change }
        when (val outcome = repository.pushSaves(gameId, changes)) {
            is GameSavePushOutcome.Ack -> {
                sent.forEach { (key, pending) ->
                    if (pendingChanges[key]?.seq == pending.seq) pendingChanges.remove(key)
                }
                sendJson(
                    buildJsonObject {
                        put("type", "mt:saves:ack")
                        put("game", gameId)
                        put(
                            "keys",
                            buildJsonArray {
                                outcome.keys.forEach { key -> add(JsonPrimitive(key)) }
                            },
                        )
                        put(
                            "results",
                            buildJsonArray {
                                outcome.results.forEach { item ->
                                    add(
                                        buildJsonObject {
                                            put("key", item.key)
                                            put("rev", item.rev)
                                            put("deleted", item.deleted)
                                            put("sig", item.sig)
                                        },
                                    )
                                }
                            },
                        )
                    },
                )
            }

            is GameSavePushOutcome.Conflict -> {
                outcome.conflicts.forEach { conflict ->
                    if (pendingChanges[conflict.key]?.seq == sent[conflict.key]?.seq) {
                        pendingChanges.remove(conflict.key)
                    }
                }
                sendJson(
                    buildJsonObject {
                        put("type", "mt:saves:conflict")
                        put("game", gameId)
                        put(
                            "conflicts",
                            buildJsonArray {
                                outcome.conflicts.forEach { conflict ->
                                    add(
                                        buildJsonObject {
                                            put("key", conflict.key)
                                            put("exists", conflict.exists)
                                            put("value", conflict.value)
                                            put("value_type", conflict.valueType)
                                            put("rev", conflict.rev)
                                            put("deleted", conflict.deleted)
                                            put("sig", conflict.sig)
                                        },
                                    )
                                }
                            },
                        )
                    },
                )
            }

            is GameSavePushOutcome.Failure -> Unit
        }
        if (pendingChanges.isNotEmpty()) scheduleFlush()
    }

    private fun handlePayRequest(message: JsonObject) {
        val requestId = message.str("request_id").orEmpty()
        if (!RequestIdRe.matches(requestId)) return
        if (activePayment != null) {
            sendPayFailedRaw(requestId, "payment_in_progress", message)
            return
        }
        val user = currentUser()
        if (user == null) {
            sendPayFailedRaw(requestId, "unauthorized", message)
            return
        }
        val amount = message.long("amount_kopecks")
        if (amount == null || amount < MinPaymentKopecks) {
            sendPayFailedRaw(requestId, "amount_too_small", message)
            return
        }
        if (amount > MaxPaymentKopecks) {
            sendPayFailedRaw(requestId, "amount_too_large", message)
            return
        }
        val title = cleanText(message.str("title"), 120)
        if (title.isEmpty()) {
            sendPayFailedRaw(requestId, "invalid_title", message)
            return
        }
        val rawCurrency = cleanText(message.str("currency"), 8).uppercase()
        val currency = if (CurrencyRe.matches(rawCurrency)) {
            rawCurrency
        } else {
            user.currency.ifBlank { DefaultCurrency }
        }
        val request = GamePaymentData(
            requestId = requestId,
            amountKopecks = amount,
            currency = currency,
            title = title,
            description = cleanText(message.str("description"), 120),
            itemId = cleanText(message.str("item_id"), 64),
            metadata = message["metadata"] as? JsonObject,
        )
        activePayment = ActivePayment(request, PaymentPhase.Confirm)
        onPaymentRequest(request)
        sendPayState(request, StatusOpened)
    }

    private fun sendPayFailedRaw(
        requestId: String,
        code: String,
        message: JsonObject,
    ) {
        val user = currentUser()
        val amount = message.long("amount_kopecks") ?: 0
        val rawCurrency = cleanText(message.str("currency"), 8).uppercase()
        val currency = if (CurrencyRe.matches(rawCurrency)) {
            rawCurrency
        } else {
            user?.currency?.ifBlank { DefaultCurrency } ?: DefaultCurrency
        }
        sendJson(
            buildJsonObject {
                put("type", "mt:pay:state")
                put("game", gameId)
                put("request_id", requestId)
                put("status", StatusFailed)
                put("payment_id", "")
                put("amount_kopecks", amount)
                put("currency", currency)
                put("balance_kopecks", user?.let(::walletKopecks) ?: 0)
                put("code", code)
                put("message", "")
            },
        )
    }

    private fun handlePayCancel(message: JsonObject) {
        val requestId = message.str("request_id").orEmpty()
        val active = activePayment ?: return
        if (active.request.requestId != requestId) return
        if (active.phase == PaymentPhase.Processing) return
        if (active.phase == PaymentPhase.Confirm) {
            sendPayState(active.request, StatusCanceled)
        }
        activePayment = null
        onPaymentClosed()
    }

    private fun sendPayState(
        request: GamePaymentData,
        status: String,
        paymentId: String = "",
        amountKopecks: Long = request.amountKopecks,
        currency: String = request.currency,
        balanceKopecks: Long = currentBalanceKopecks(),
        code: String = "",
        message: String = "",
    ) {
        sendJson(
            buildJsonObject {
                put("type", "mt:pay:state")
                put("game", gameId)
                put("request_id", request.requestId)
                put("status", status)
                put("payment_id", paymentId)
                put("amount_kopecks", amountKopecks)
                put("currency", currency)
                put("balance_kopecks", balanceKopecks)
                put("code", code)
                put("message", message)
            },
        )
    }

    private fun sendJson(message: JsonObject) {
        sender?.invoke(message.toString())
    }

    private fun currentUser(): AuthUser? =
        (authRepository.session.value as? SessionState.Authorized)?.user

    private fun currentBalanceKopecks(): Long =
        currentUser()?.let(::walletKopecks) ?: 0

    private fun walletKopecks(user: AuthUser): Long =
        (user.wallet * 100.0).roundToLong().coerceAtLeast(0)

    private companion object {
        const val SaveFlushDelayMs = 600L
        const val MinPaymentKopecks = 1000L
        const val MaxPaymentKopecks = 500000L
        const val DefaultCurrency = "RUB"
        const val DeviceMobile = "mobile"
        const val WalletPaymentFailedCode = "wallet_payment_failed"

        const val TypeSavesReady = "mt:saves:ready"
        const val TypeAccountReady = "mt:account:ready"
        const val TypeSessionReady = "mt:session:ready"
        const val TypeWalletReady = "mt:wallet:ready"
        const val TypeRoomState = "mt:room:state"
        const val TypeSavesChanges = "mt:saves:changes"
        const val TypePayRequest = "mt:pay:request"
        const val TypePayCancel = "mt:pay:cancel"

        const val StatusOpened = "opened"
        const val StatusProcessing = "processing"
        const val StatusPaid = "paid"
        const val StatusCanceled = "canceled"
        const val StatusFailed = "failed"

        val RequestIdRe = Regex("^pay_[a-f0-9]{16,64}$")
        val CurrencyRe = Regex("^[A-Z]{3}$")

        val BridgeJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
            explicitNulls = false
        }
    }
}

private fun JsonObject.toSaveChange(): GameSaveChange? {
    val key = str("key")?.takeIf { it.isNotBlank() } ?: return null
    return GameSaveChange(
        key = key,
        value = str("value").orEmpty(),
        valueType = str("value_type") ?: "string",
        deleted = bool("deleted") ?: false,
        baseRev = long("base_rev") ?: 0,
        baseSig = str("base_sig").orEmpty(),
    )
}

private val ControlCharsRe = Regex("[\\u0000-\\u001f\\u007f-\\u009f]")
private val WhitespaceRe = Regex("\\s+")
private val RoomRe = Regex("^[A-Z0-9]{3,12}$")

private fun cleanText(value: String?, limit: Int): String {
    val text = value.orEmpty()
        .replace(ControlCharsRe, " ")
        .replace(WhitespaceRe, " ")
        .trim()
    return if (text.length > limit) text.take(limit).trim() else text
}

private fun normalizeRoom(value: String?): String {
    val room = value.orEmpty().trim().uppercase()
    return if (RoomRe.matches(room)) room else ""
}

private fun AuthError.isRetryable(): Boolean =
    this is AuthError.Network || (this is AuthError.Server && status >= 500)

private fun JsonObject.str(name: String): String? =
    get(name)?.let { element -> runCatching { element.jsonPrimitive.contentOrNull }.getOrNull() }

private fun JsonObject.long(name: String): Long? =
    get(name)?.let { element ->
        runCatching {
            element.jsonPrimitive.longOrNull ?: element.jsonPrimitive.doubleOrNull?.roundToLong()
        }.getOrNull()
    }

private fun JsonObject.bool(name: String): Boolean? =
    get(name)?.let { element -> runCatching { element.jsonPrimitive.booleanOrNull }.getOrNull() }
