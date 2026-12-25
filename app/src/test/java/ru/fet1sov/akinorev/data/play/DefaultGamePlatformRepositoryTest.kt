package ru.fet1sov.akinorev.data.play

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import ru.fet1sov.akinorev.data.auth.SessionManager
import ru.fet1sov.akinorev.data.auth.asDomain
import ru.fet1sov.akinorev.data.remote.ApiClient
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.remote.dto.GameSaveEntryDto
import ru.fet1sov.akinorev.data.remote.dto.GameSaveResultDto
import ru.fet1sov.akinorev.data.remote.dto.GameSavesPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.GameSavesUpdatePayloadDto
import ru.fet1sov.akinorev.data.remote.dto.GameSavesUpdateRequest
import ru.fet1sov.akinorev.data.remote.dto.GameSessionDto
import ru.fet1sov.akinorev.data.remote.dto.GameSessionPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.WalletPaymentPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.WalletPaymentRequest
import ru.fet1sov.akinorev.testing.ApiFixtures
import ru.fet1sov.akinorev.testing.FakeAcinorevApi
import ru.fet1sov.akinorev.testing.InMemorySessionStorage

class DefaultGamePlatformRepositoryTest {
    private val api = FakeAcinorevApi()
    private val sessionManager = SessionManager(InMemorySessionStorage())
    private val repository = DefaultGamePlatformRepository(api, ApiClient(api, sessionManager))

    @Before
    fun authorizeSession() = runBlocking {
        sessionManager.save(ApiFixtures.user.asDomain(), ApiFixtures.tokens.asDomain())
    }

    @Test
    fun fetchSaves_mapsEntries() = runTest {
        api.onGetGameSaves = {
            ApiFixtures.success(
                GameSavesPayloadDto(
                    gameId = "game-1",
                    rev = 3,
                    publicKey = "pk",
                    saves = listOf(
                        GameSaveEntryDto(
                            key = "xp",
                            value = "10",
                            valueType = "number",
                            rev = 3,
                            deleted = false,
                            sig = "s",
                        ),
                    ),
                ),
            )
        }

        val snapshot = (repository.fetchSaves("game-1") as AuthResult.Success).value

        assertEquals(3L, snapshot.rev)
        assertEquals("pk", snapshot.publicKey)
        val entry = snapshot.saves.getValue("xp")
        assertEquals("10", entry.value)
        assertEquals("number", entry.valueType)
        assertEquals("s", entry.sig)
    }

    @Test
    fun pushSaves_parsesConflictsFromConflictResponse() = runTest {
        val body = """{"data":{"code":"save_conflict","conflicts":[{"key":"xp","exists":true,"value":"20","value_type":"number","rev":4,"deleted":false,"sig":"s4"}]}}"""
        api.onPutGameSaves = { _, _ ->
            Response.error(409, body.toResponseBody("application/json".toMediaType()))
        }

        val outcome = repository.pushSaves(
            "game-1",
            listOf(GameSaveChange("xp", "10", "number", false, 1, "s1")),
        )

        val conflict = (outcome as GameSavePushOutcome.Conflict).conflicts.single()
        assertEquals("xp", conflict.key)
        assertTrue(conflict.exists)
        assertEquals("20", conflict.value)
        assertEquals("number", conflict.valueType)
        assertEquals(4L, conflict.rev)
        assertEquals("s4", conflict.sig)
    }

    @Test
    fun pushSaves_returnsAck() = runTest {
        var captured: GameSavesUpdateRequest? = null
        api.onPutGameSaves = { _, body ->
            captured = body
            ApiFixtures.success(
                GameSavesUpdatePayloadDto(
                    gameId = "game-1",
                    rev = 2,
                    results = listOf(GameSaveResultDto("xp", 2, false, "s2")),
                ),
            )
        }

        val outcome = repository.pushSaves(
            "game-1",
            listOf(GameSaveChange("xp", "10", "number", false, 1, "s1")),
        ) as GameSavePushOutcome.Ack

        assertEquals(listOf("xp"), outcome.keys)
        assertEquals("s2", outcome.results.single().sig)
        assertEquals(1L, captured!!.changes.single().baseRev)
        assertEquals("10", captured!!.changes.single().value)
    }

    @Test
    fun fetchSession_returnsInfoWhenAvailable() = runTest {
        api.onGetGamePlaySession = {
            ApiFixtures.success(
                GameSessionPayloadDto(
                    gameId = "game-1",
                    session = GameSessionDto(
                        url = "wss://relay/ws",
                        key = "ask_key12345",
                        available = true,
                    ),
                ),
            )
        }

        val info = (repository.fetchSession("game-1") as AuthResult.Success).value

        assertEquals("wss://relay/ws", info?.url)
        assertEquals("ask_key12345", info?.key)
    }

    @Test
    fun fetchSession_returnsNullWhenUnavailable() = runTest {
        api.onGetGamePlaySession = {
            ApiFixtures.success(
                GameSessionPayloadDto(
                    gameId = "game-1",
                    session = GameSessionDto(url = "", key = "", available = false),
                ),
            )
        }

        assertNull((repository.fetchSession("game-1") as AuthResult.Success).value)
    }

    @Test
    fun payFromWallet_sendsRequestAndMapsResult() = runTest {
        var captured: WalletPaymentRequest? = null
        api.onPayWithWallet = { body ->
            captured = body
            ApiFixtures.success(
                WalletPaymentPayloadDto(
                    paymentId = "pay-1",
                    status = "succeeded",
                    paid = true,
                    amountKopecks = 1000,
                    currency = "RUB",
                    balanceKopecks = 400,
                ),
            )
        }

        val payment = GamePaymentData(
            requestId = "pay_abcdef0123456789",
            amountKopecks = 1000,
            currency = "RUB",
            title = "Title",
            description = "Desc",
            itemId = "item-1",
            metadata = buildJsonObject { put("k", "v") },
        )

        val result = (repository.payFromWallet("game-1", payment) as AuthResult.Success).value

        assertEquals("pay-1", result.paymentId)
        assertEquals(400L, result.balanceKopecks)
        assertEquals("game-1", captured!!.gameId)
        assertEquals("pay_abcdef0123456789", captured!!.idempotencyKey)
        assertEquals("Title", captured!!.itemTitle)
        assertEquals("item-1", captured!!.itemId)
    }
}
