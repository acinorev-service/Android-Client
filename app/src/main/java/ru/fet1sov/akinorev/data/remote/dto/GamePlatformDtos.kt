package ru.fet1sov.akinorev.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class GameSaveEntryDto(
    val key: String = "",
    val value: String = "",
    @SerialName("value_type") val valueType: String = "string",
    val rev: Long = 0,
    val deleted: Boolean = false,
    val sig: String = "",
)

@Serializable
data class GameSavesPayloadDto(
    @SerialName("game_id") val gameId: String = "",
    val rev: Long = 0,
    @SerialName("public_key") val publicKey: String = "",
    val saves: List<GameSaveEntryDto> = emptyList(),
)

@Serializable
data class GameSaveChangeDto(
    val key: String = "",
    val value: String = "",
    @SerialName("value_type") val valueType: String = "string",
    val deleted: Boolean = false,
    @SerialName("base_rev") val baseRev: Long = 0,
    @SerialName("base_sig") val baseSig: String = "",
)

@Serializable
data class GameSavesUpdateRequest(
    val changes: List<GameSaveChangeDto> = emptyList(),
)

@Serializable
data class GameSaveResultDto(
    val key: String = "",
    val rev: Long = 0,
    val deleted: Boolean = false,
    val sig: String = "",
)

@Serializable
data class GameSavesUpdatePayloadDto(
    @SerialName("game_id") val gameId: String = "",
    val rev: Long = 0,
    val results: List<GameSaveResultDto> = emptyList(),
)

@Serializable
data class GameSaveConflictDto(
    val key: String = "",
    val exists: Boolean = false,
    val value: String = "",
    @SerialName("value_type") val valueType: String = "string",
    val rev: Long = 0,
    val deleted: Boolean = false,
    val sig: String = "",
)

@Serializable
data class GameSaveConflictPayloadDto(
    val code: String = "",
    val conflicts: List<GameSaveConflictDto> = emptyList(),
)

@Serializable
data class GameSessionDto(
    val url: String = "",
    val key: String = "",
    val available: Boolean = false,
    val error: String = "",
)

@Serializable
data class GameSessionPayloadDto(
    @SerialName("game_id") val gameId: String = "",
    val session: GameSessionDto? = null,
)

@Serializable
data class WalletPaymentRequest(
    @SerialName("amount_kopecks") val amountKopecks: Long,
    @SerialName("game_id") val gameId: String,
    @SerialName("item_id") val itemId: String = "",
    @SerialName("item_title") val itemTitle: String = "",
    val description: String = "",
    @SerialName("idempotency_key") val idempotencyKey: String,
    val metadata: JsonElement? = null,
)

@Serializable
data class WalletPaymentPayloadDto(
    @SerialName("payment_id") val paymentId: String = "",
    val status: String = "",
    val paid: Boolean = false,
    @SerialName("amount_kopecks") val amountKopecks: Long = 0,
    val currency: String = "RUB",
    @SerialName("balance_kopecks") val balanceKopecks: Long = 0,
)
