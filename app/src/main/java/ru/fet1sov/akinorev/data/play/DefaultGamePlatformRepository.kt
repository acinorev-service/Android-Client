package ru.fet1sov.akinorev.data.play

import kotlinx.serialization.json.Json
import ru.fet1sov.akinorev.data.remote.AcinorevApi
import ru.fet1sov.akinorev.data.remote.AcinorevJson
import ru.fet1sov.akinorev.data.remote.ApiClient
import ru.fet1sov.akinorev.data.remote.AuthError
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.data.remote.dto.ApiEnvelope
import ru.fet1sov.akinorev.data.remote.dto.GameSaveChangeDto
import ru.fet1sov.akinorev.data.remote.dto.GameSaveConflictPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.GameSaveEntryDto
import ru.fet1sov.akinorev.data.remote.dto.GameSaveResultDto
import ru.fet1sov.akinorev.data.remote.dto.GameSavesPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.GameSavesUpdateRequest
import ru.fet1sov.akinorev.data.remote.dto.GameSessionPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.WalletPaymentPayloadDto
import ru.fet1sov.akinorev.data.remote.dto.WalletPaymentRequest

class DefaultGamePlatformRepository(
    private val api: AcinorevApi,
    private val client: ApiClient,
    private val json: Json = AcinorevJson.instance,
) : GamePlatformRepository {
    override suspend fun fetchSaves(gameId: String): AuthResult<GameSavesSnapshot> =
        when (val result = client.execute { api.getGameSaves(gameId) }) {
            is AuthResult.Success -> AuthResult.Success(result.value.toSnapshot())
            is AuthResult.Failure -> result
        }

    override suspend fun pushSaves(
        gameId: String,
        changes: List<GameSaveChange>,
    ): GameSavePushOutcome {
        val request = GameSavesUpdateRequest(
            changes = changes.map { change ->
                GameSaveChangeDto(
                    key = change.key,
                    value = change.value,
                    valueType = change.valueType,
                    deleted = change.deleted,
                    baseRev = change.baseRev,
                    baseSig = change.baseSig,
                )
            },
        )
        return when (val result = client.execute { api.putGameSaves(gameId, request) }) {
            is AuthResult.Success -> GameSavePushOutcome.Ack(
                keys = changes.map { it.key },
                results = result.value.results.map { it.toDomain() },
            )

            is AuthResult.Failure -> {
                val error = result.error
                if (error is AuthError.Server && error.code == SaveConflictCode) {
                    val conflicts = parseConflicts(error.details)
                    if (conflicts.isNotEmpty()) {
                        GameSavePushOutcome.Conflict(conflicts)
                    } else {
                        GameSavePushOutcome.Failure(error)
                    }
                } else {
                    GameSavePushOutcome.Failure(error)
                }
            }
        }
    }

    override suspend fun fetchSession(gameId: String): AuthResult<GameSessionInfo?> =
        when (val result = client.execute { api.getGamePlaySession(gameId) }) {
            is AuthResult.Success -> {
                val session = result.value.session
                if (session == null || !session.available || session.url.isBlank()) {
                    AuthResult.Success(null)
                } else {
                    AuthResult.Success(
                        GameSessionInfo(
                            url = session.url,
                            key = session.key,
                            available = session.available,
                            error = session.error,
                        ),
                    )
                }
            }

            is AuthResult.Failure -> result
        }

    override suspend fun payFromWallet(
        gameId: String,
        payment: GamePaymentData,
    ): AuthResult<WalletPaymentResult> =
        when (
            val result = client.execute {
                api.payWithWallet(
                    WalletPaymentRequest(
                        amountKopecks = payment.amountKopecks,
                        gameId = gameId,
                        itemId = payment.itemId,
                        itemTitle = payment.title,
                        description = payment.description,
                        idempotencyKey = payment.requestId,
                        metadata = payment.metadata,
                    ),
                )
            }
        ) {
            is AuthResult.Success -> result.value.toDomain()
            is AuthResult.Failure -> result
        }

    private fun parseConflicts(raw: String?): List<GameSaveConflict> {
        if (raw.isNullOrBlank()) return emptyList()
        val payload = runCatching {
            json.decodeFromString(
                ApiEnvelope.serializer(GameSaveConflictPayloadDto.serializer()),
                raw,
            ).data
        }.getOrNull() ?: return emptyList()
        return payload.conflicts.map { conflict ->
            GameSaveConflict(
                key = conflict.key,
                exists = conflict.exists,
                value = conflict.value,
                valueType = conflict.valueType,
                rev = conflict.rev,
                deleted = conflict.deleted,
                sig = conflict.sig,
            )
        }
    }

    private companion object {
        const val SaveConflictCode = "save_conflict"
    }
}

private fun GameSavesPayloadDto.toSnapshot(): GameSavesSnapshot = GameSavesSnapshot(
    rev = rev,
    publicKey = publicKey,
    saves = saves.associate { entry ->
        entry.key to entry.toEntry()
    },
)

private fun GameSaveEntryDto.toEntry(): GameSaveEntry = GameSaveEntry(
    value = value,
    valueType = valueType.ifBlank { "string" },
    rev = rev,
    deleted = deleted,
    sig = sig,
)

private fun GameSaveResultDto.toDomain(): GameSaveResult = GameSaveResult(
    key = key,
    rev = rev,
    deleted = deleted,
    sig = sig,
)

private fun WalletPaymentPayloadDto.toDomain(): AuthResult<WalletPaymentResult> {
    if (paymentId.isBlank()) return AuthResult.Failure(AuthError.Unexpected)
    return AuthResult.Success(
        WalletPaymentResult(
            paymentId = paymentId,
            amountKopecks = amountKopecks,
            currency = currency.ifBlank { "RUB" },
            balanceKopecks = balanceKopecks,
        ),
    )
}
