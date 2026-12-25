package ru.fet1sov.akinorev.feature.games.play

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ru.fet1sov.akinorev.MainDispatcherRule
import ru.fet1sov.akinorev.data.auth.DefaultAuthRepository
import ru.fet1sov.akinorev.data.auth.SessionManager
import ru.fet1sov.akinorev.data.auth.asDomain
import ru.fet1sov.akinorev.data.play.GamePaymentData
import ru.fet1sov.akinorev.data.play.GameSaveConflict
import ru.fet1sov.akinorev.data.play.GameSaveEntry
import ru.fet1sov.akinorev.data.play.GameSavePushOutcome
import ru.fet1sov.akinorev.data.play.GameSaveResult
import ru.fet1sov.akinorev.data.play.GameSavesSnapshot
import ru.fet1sov.akinorev.data.play.GameSessionInfo
import ru.fet1sov.akinorev.data.play.WalletPaymentResult
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.remote.dto.ProfilePayloadDto
import ru.fet1sov.akinorev.testing.ApiFixtures
import ru.fet1sov.akinorev.testing.FakeAcinorevApi
import ru.fet1sov.akinorev.testing.FakeGamePlatformRepository
import ru.fet1sov.akinorev.testing.InMemorySessionStorage

@OptIn(ExperimentalCoroutinesApi::class)
class GamePlatformBridgeTest {
    private val mainDispatcher = StandardTestDispatcher()
    private val api = FakeAcinorevApi()
    private val sessionManager = SessionManager(InMemorySessionStorage())
    private val authRepository = DefaultAuthRepository(api, sessionManager)
    private val repository = FakeGamePlatformRepository()

    private val sent = mutableListOf<JsonObject>()
    private val paymentRequests = mutableListOf<GamePaymentData>()
    private val paymentErrors = mutableListOf<String>()
    private var paymentProcessing = 0
    private var paymentClosed = 0
    private var roomState: Pair<String, Boolean>? = null

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(mainDispatcher)

    private suspend fun authorize(wallet: Double = 0.0) {
        sessionManager.save(
            ApiFixtures.user.copy(
                wallet = wallet,
                avatar = "https://cdn.akinorev.su/f/avatar.webp",
                currency = "RUB",
            ).asDomain(),
            ApiFixtures.tokens.asDomain(),
        )
    }

    private fun TestScope.createBridge(room: String = ""): GamePlatformBridge {
        val bridge = GamePlatformBridge(
            gameId = GameId,
            repository = repository,
            authRepository = authRepository,
            scope = this,
            localeProvider = { "ru" },
            roomProvider = { room },
            onPaymentRequest = { paymentRequests.add(it) },
            onPaymentProcessing = { paymentProcessing += 1 },
            onPaymentError = { paymentErrors.add(it) },
            onPaymentClosed = { paymentClosed += 1 },
            onRoomState = { value, active -> roomState = value to active },
        )
        bridge.attach { raw -> sent.add(Json.parseToJsonElement(raw).jsonObject) }
        return bridge
    }

    @Test
    fun savesReady_sendsInitAndAcknowledgesChanges() = runTest(mainDispatcher) {
        authorize()
        repository.savesResult = AuthResult.Success(
            GameSavesSnapshot(
                rev = 2,
                publicKey = "pk",
                saves = mapOf("tanks_xp" to GameSaveEntry("100", "number", 2, false, "sig")),
            ),
        )
        repository.pushResult = GameSavePushOutcome.Ack(
            keys = listOf("tanks_xp"),
            results = listOf(GameSaveResult("tanks_xp", 3, false, "sig2")),
        )
        val bridge = createBridge()

        bridge.postMessage("""{"type":"mt:saves:ready","game":"$GameId","device":"mobile"}""")
        advanceUntilIdle()

        val init = sent.single { it.str("type") == "mt:saves:init" }
        assertEquals("user-1", init.str("user"))
        assertEquals("ru", init.str("locale"))
        assertEquals("mobile", init.str("device"))
        assertEquals("pk", init.str("public_key"))
        assertEquals(2L, init.long("rev"))
        val entry = init["saves"]!!.jsonObject["tanks_xp"]!!.jsonObject
        assertEquals("100", entry.str("value"))
        assertEquals("number", entry.str("value_type"))
        assertEquals("sig", entry.str("sig"))
        assertEquals("ru", sent.single { it.str("type") == "mt:saves:locale" }.str("locale"))
        assertTrue(sent.any { it.str("type") == "mt:room:query" })

        bridge.postMessage(
            """{"type":"mt:saves:changes","game":"$GameId","changes":[{"key":"tanks_xp","value":"150","value_type":"number","deleted":false,"base_rev":2,"base_sig":"sig"}]}""",
        )
        advanceUntilIdle()

        assertEquals(1, repository.pushedChanges.size)
        val change = repository.pushedChanges.single().single()
        assertEquals("tanks_xp", change.key)
        assertEquals("150", change.value)
        assertEquals(2L, change.baseRev)
        assertEquals("sig", change.baseSig)
        val ack = sent.single { it.str("type") == "mt:saves:ack" }
        assertEquals("tanks_xp", ack["keys"]!!.jsonArray.single().jsonPrimitive.content)
        val result = ack["results"]!!.jsonArray.single().jsonObject
        assertEquals(3L, result.long("rev"))
        assertEquals("sig2", result.str("sig"))
    }

    @Test
    fun savesChanges_sendsConflict() = runTest(mainDispatcher) {
        authorize()
        repository.pushResult = GameSavePushOutcome.Conflict(
            listOf(GameSaveConflict("k", true, "v", "string", 4, false, "s")),
        )
        val bridge = createBridge()
        bridge.postMessage("""{"type":"mt:saves:ready","game":"$GameId"}""")
        advanceUntilIdle()
        bridge.postMessage(
            """{"type":"mt:saves:changes","game":"$GameId","changes":[{"key":"k","value":"x","value_type":"string","deleted":false,"base_rev":1,"base_sig":"old"}]}""",
        )
        advanceUntilIdle()

        val conflict = sent.single { it.str("type") == "mt:saves:conflict" }
        val item = conflict["conflicts"]!!.jsonArray.single().jsonObject
        assertEquals("k", item.str("key"))
        assertEquals(true, item.bool("exists"))
        assertEquals("v", item.str("value"))
        assertEquals("string", item.str("value_type"))
        assertEquals(4L, item.long("rev"))
    }

    @Test
    fun accountSessionWallet_areSentToPage() = runTest(mainDispatcher) {
        authorize(wallet = 12.5)
        repository.sessionResult = AuthResult.Success(
            GameSessionInfo("wss://relay.example/ws", "ask_test12345", true, ""),
        )
        val bridge = createBridge(room = "abc123")
        bridge.postMessage("""{"type":"mt:account:ready","game":"$GameId"}""")
        bridge.postMessage("""{"type":"mt:session:ready","game":"$GameId"}""")
        bridge.postMessage("""{"type":"mt:wallet:ready","game":"$GameId"}""")
        advanceUntilIdle()

        val account = sent.single { it.str("type") == "mt:account:init" }
        assertEquals("user-1", account.str("user_id"))
        assertEquals("fet1sov", account.str("nickname"))
        assertEquals("https://cdn.akinorev.su/f/avatar.webp", account.str("avatar"))
        val session = sent.single { it.str("type") == "mt:session:init" }
        assertEquals("wss://relay.example/ws", session.str("url"))
        assertEquals("ask_test12345", session.str("key"))
        assertEquals("ABC123", session.str("room"))
        val wallet = sent.single { it.str("type") == "mt:wallet:init" }
        assertEquals(1250L, wallet.long("balance_kopecks"))
        assertEquals("RUB", wallet.str("currency"))
    }

    @Test
    fun roomState_updatesCallback() = runTest(mainDispatcher) {
        authorize()
        val bridge = createBridge()
        bridge.postMessage("""{"type":"mt:room:state","game":"$GameId","room":"room34","active":true}""")
        advanceUntilIdle()
        assertEquals("ROOM34" to true, roomState)
    }

    @Test
    fun paymentRequest_canceled() = runTest(mainDispatcher) {
        authorize()
        val bridge = createBridge()
        bridge.postMessage(
            """{"type":"mt:pay:request","game":"$GameId","request_id":"pay_0123456789abcdef","amount_kopecks":1000,"currency":"RUB","item_id":"item-1","title":"Extra lives","description":"Bundle"}""",
        )
        advanceUntilIdle()

        val request = paymentRequests.single()
        assertEquals("pay_0123456789abcdef", request.requestId)
        assertEquals(1000L, request.amountKopecks)
        assertEquals("Extra lives", request.title)
        assertEquals("opened", sent.single { it.str("type") == "mt:pay:state" }.str("status"))

        bridge.cancelPayment()
        advanceUntilIdle()

        val states = sent.filter { it.str("type") == "mt:pay:state" }
        assertEquals(listOf("opened", "canceled"), states.map { it.str("status") })
        assertEquals(1, paymentClosed)
        assertEquals(0, repository.paymentCalls)
    }

    @Test
    fun paymentConfirm_paidUpdatesStateAndProfile() = runTest(mainDispatcher) {
        authorize(wallet = 5.0)
        repository.paymentResult = AuthResult.Success(
            WalletPaymentResult("payment-1", 1000, "RUB", 400),
        )
        var profileFetched = false
        api.onGetProfile = {
            profileFetched = true
            ApiFixtures.success(ProfilePayloadDto(user = ApiFixtures.user.copy(wallet = 4.0)))
        }
        val bridge = createBridge()
        bridge.postMessage(
            """{"type":"mt:pay:request","game":"$GameId","request_id":"pay_abcdef0123456789","amount_kopecks":1000,"currency":"RUB","item_id":"item-1","title":"Extra lives"}""",
        )
        advanceUntilIdle()

        bridge.confirmPayment()
        advanceUntilIdle()

        val states = sent.filter { it.str("type") == "mt:pay:state" }
        assertEquals(listOf("opened", "processing", "paid"), states.map { it.str("status") })
        val paid = states.last()
        assertEquals("payment-1", paid.str("payment_id"))
        assertEquals(400L, paid.long("balance_kopecks"))
        assertEquals(1000L, paid.long("amount_kopecks"))
        assertTrue(profileFetched)
        assertEquals(1, paymentClosed)
        assertEquals(1, paymentProcessing)
        assertEquals(1, repository.paymentCalls)
    }

    @Test
    fun paymentRequest_rejectsSmallAmount() = runTest(mainDispatcher) {
        authorize()
        val bridge = createBridge()
        bridge.postMessage(
            """{"type":"mt:pay:request","game":"$GameId","request_id":"pay_0123456789abcdef","amount_kopecks":100,"currency":"RUB","title":"Tiny"}""",
        )
        advanceUntilIdle()

        assertTrue(paymentRequests.isEmpty())
        val failed = sent.single { it.str("type") == "mt:pay:state" }
        assertEquals("failed", failed.str("status"))
        assertEquals("amount_too_small", failed.str("code"))
        assertEquals(0, repository.paymentCalls)
        assertTrue(paymentErrors.isEmpty())
    }

    private companion object {
        const val GameId = "game-1"
    }
}

private fun JsonObject.str(name: String): String? = get(name)?.jsonPrimitive?.contentOrNull

private fun JsonObject.long(name: String): Long? = get(name)?.jsonPrimitive?.longOrNull

private fun JsonObject.bool(name: String): Boolean? = get(name)?.jsonPrimitive?.booleanOrNull
