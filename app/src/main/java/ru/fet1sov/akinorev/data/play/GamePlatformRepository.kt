package ru.fet1sov.akinorev.data.play

import kotlinx.serialization.json.JsonElement
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult

data class GameSaveEntry(
    val value: String,
    val valueType: String,
    val rev: Long,
    val deleted: Boolean,
    val sig: String,
)

data class GameSavesSnapshot(
    val rev: Long,
    val publicKey: String,
    val saves: Map<String, GameSaveEntry>,
)

data class GameSaveChange(
    val key: String,
    val value: String,
    val valueType: String,
    val deleted: Boolean,
    val baseRev: Long,
    val baseSig: String,
)

data class GameSaveResult(
    val key: String,
    val rev: Long,
    val deleted: Boolean,
    val sig: String,
)

data class GameSaveConflict(
    val key: String,
    val exists: Boolean,
    val value: String,
    val valueType: String,
    val rev: Long,
    val deleted: Boolean,
    val sig: String,
)

sealed interface GameSavePushOutcome {
    data class Ack(
        val keys: List<String>,
        val results: List<GameSaveResult>,
    ) : GameSavePushOutcome

    data class Conflict(
        val conflicts: List<GameSaveConflict>,
    ) : GameSavePushOutcome

    data class Failure(
        val error: AuthError,
    ) : GameSavePushOutcome
}

data class GameSessionInfo(
    val url: String,
    val key: String,
    val available: Boolean,
    val error: String,
)

data class GamePaymentData(
    val requestId: String,
    val amountKopecks: Long,
    val currency: String,
    val title: String,
    val description: String,
    val itemId: String,
    val metadata: JsonElement?,
)

data class WalletPaymentResult(
    val paymentId: String,
    val amountKopecks: Long,
    val currency: String,
    val balanceKopecks: Long,
)

interface GamePlatformRepository {
    suspend fun fetchSaves(gameId: String): AuthResult<GameSavesSnapshot>

    suspend fun pushSaves(gameId: String, changes: List<GameSaveChange>): GameSavePushOutcome

    suspend fun fetchSession(gameId: String): AuthResult<GameSessionInfo?>

    suspend fun payFromWallet(gameId: String, payment: GamePaymentData): AuthResult<WalletPaymentResult>
}
