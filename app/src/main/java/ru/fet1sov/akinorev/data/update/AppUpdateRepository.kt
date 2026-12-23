package ru.fet1sov.akinorev.data.update

import ru.fet1sov.akinorev.BuildConfig
import ru.fet1sov.akinorev.data.remote.AcinorevApi
import ru.fet1sov.akinorev.data.remote.ApiClient
import ru.fet1sov.akinorev.data.remote.AuthResult
import ru.fet1sov.akinorev.model.AppUpdate

interface AppUpdateRepository {
    suspend fun checkForUpdate(): AuthResult<AppUpdate?>
}

class DefaultAppUpdateRepository(
    private val api: AcinorevApi,
    private val client: ApiClient,
) : AppUpdateRepository {
    override suspend fun checkForUpdate(): AuthResult<AppUpdate?> {
        return when (
            val result = client.execute(retryOnUnauthorized = false) {
                api.checkAppUpdate(
                    platform = PLATFORM_ANDROID,
                    versionCode = BuildConfig.VERSION_CODE,
                )
            }
        ) {
            is AuthResult.Success -> AuthResult.Success(result.value.toDomain())
            is AuthResult.Failure -> result
        }
    }

    private fun ru.fet1sov.akinorev.data.remote.dto.AppUpdateDto.toDomain(): AppUpdate? {
        if (!updateAvailable || versionCode <= BuildConfig.VERSION_CODE) return null
        val url = downloadUrl?.trim().orEmpty()
        if (url.isBlank()) return null
        return AppUpdate(
            versionCode = versionCode,
            versionName = versionName?.trim().orEmpty().ifBlank { versionCode.toString() },
            releaseNotes = releaseNotes?.trim().orEmpty(),
            downloadUrl = url,
            sha256 = sha256?.trim()?.lowercase().orEmpty(),
            sizeBytes = sizeBytes,
            required = required || force,
        )
    }

    private companion object {
        const val PLATFORM_ANDROID = "android"
    }
}
