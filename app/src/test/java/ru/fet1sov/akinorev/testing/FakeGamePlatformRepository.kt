package ru.fet1sov.akinorev.testing

import ru.fet1sov.akinorev.data.play.GamePaymentData
import ru.fet1sov.akinorev.data.play.GamePlatformRepository
import ru.fet1sov.akinorev.data.play.GameSaveChange
import ru.fet1sov.akinorev.data.play.GameSavePushOutcome
import ru.fet1sov.akinorev.data.play.GameSavesSnapshot
import ru.fet1sov.akinorev.data.play.GameSessionInfo
import ru.fet1sov.akinorev.data.play.WalletPaymentResult
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult

class FakeGamePlatformRepository : GamePlatformRepository {
    var savesResult: AuthResult<GameSavesSnapshot> =
        AuthResult.Success(GameSavesSnapshot(rev = 0, publicKey = "", saves = emptyMap()))
    var pushResult: GameSavePushOutcome = GameSavePushOutcome.Ack(keys = emptyList(), results = emptyList())
    var sessionResult: AuthResult<GameSessionInfo?> = AuthResult.Success(null)
    var paymentResult: AuthResult<WalletPaymentResult> =
        AuthResult.Failure(AuthError.Server("wallet_payment_failed", 500))

    val pushedChanges = mutableListOf<List<GameSaveChange>>()
    val paymentRequests = mutableListOf<GamePaymentData>()
    var fetchSavesCalls = 0
    var fetchSessionCalls = 0
    var paymentCalls = 0

    override suspend fun fetchSaves(gameId: String): AuthResult<GameSavesSnapshot> {
        fetchSavesCalls += 1
        return savesResult
    }

    override suspend fun pushSaves(
        gameId: String,
        changes: List<GameSaveChange>,
    ): GameSavePushOutcome {
        pushedChanges.add(changes)
        return pushResult
    }

    override suspend fun fetchSession(gameId: String): AuthResult<GameSessionInfo?> {
        fetchSessionCalls += 1
        return sessionResult
    }

    override suspend fun payFromWallet(
        gameId: String,
        payment: GamePaymentData,
    ): AuthResult<WalletPaymentResult> {
        paymentRequests.add(payment)
        paymentCalls += 1
        return paymentResult
    }
}
