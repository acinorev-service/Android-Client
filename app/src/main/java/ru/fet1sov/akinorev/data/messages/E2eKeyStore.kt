package ru.fet1sov.akinorev.data.messages

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

interface E2eKeyStore {
    fun read(userId: String): E2eKeyMaterial?

    fun write(userId: String, material: E2eKeyMaterial)

    fun clear(userId: String)
}

class SharedPreferencesE2eKeyStore(
    context: Context,
) : E2eKeyStore {
    private val preferences: SharedPreferences = context.applicationContext
        .getSharedPreferences(StoreName, Context.MODE_PRIVATE)

    override fun read(userId: String): E2eKeyMaterial? {
        if (userId.isBlank()) return null
        val privateJwk = preferences.getString("$userId:$PrivateKeySuffix", null)
        val publicJwk = preferences.getString("$userId:$PublicKeySuffix", null)
        if (privateJwk.isNullOrBlank() || publicJwk.isNullOrBlank()) return null
        return E2eKeyMaterial(privateJwk = privateJwk, publicJwk = publicJwk)
    }

    override fun write(userId: String, material: E2eKeyMaterial) {
        if (userId.isBlank()) return
        preferences.edit {
            putString("$userId:$PrivateKeySuffix", material.privateJwk)
            putString("$userId:$PublicKeySuffix", material.publicJwk)
        }
    }

    override fun clear(userId: String) {
        if (userId.isBlank()) return
        preferences.edit {
            remove("$userId:$PrivateKeySuffix")
            remove("$userId:$PublicKeySuffix")
        }
    }

    private companion object {
        const val StoreName = "e2e_keys"
        const val PrivateKeySuffix = "private"
        const val PublicKeySuffix = "public"
    }
}
