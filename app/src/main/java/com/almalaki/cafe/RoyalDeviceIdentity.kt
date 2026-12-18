package com.almalaki.cafe

import android.content.Context
import android.provider.Settings
import java.security.MessageDigest
import java.util.UUID

/**
 * Stable, privacy-preserving Android app device identity.
 *
 * Existing installations keep their previously registered UUID so this update
 * does not unexpectedly invalidate an already-active owner device. Fresh
 * installations derive a stable identifier from Android ID, which normally
 * survives uninstall/reinstall for the same app signing key and Android user.
 *
 * Android ID is not an IMEI and is not a hardware serial number. It is scoped
 * by Android and may change after factory reset, signing-key changes, or user
 * profile changes. Authentication and server-side single-device licensing
 * remain the actual access controls.
 */
object RoyalDeviceIdentity {
    private const val PREFS_NAME = "royal_device_identity"
    private const val INSTALLATION_ID_KEY = "installation_id"
    private const val ID_PREFIX = "android-id-v1:"

    @Synchronized
    fun getOrCreate(context: Context): String {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        // Preserve identifiers already registered by existing app installations.
        val existing = prefs.getString(INSTALLATION_ID_KEY, null)
        if (!existing.isNullOrBlank()) return existing

        val androidId = runCatching {
            Settings.Secure.getString(
                appContext.contentResolver,
                Settings.Secure.ANDROID_ID
            )?.trim()?.takeIf { it.isNotBlank() }
        }.getOrNull()

        val created = if (androidId != null) {
            ID_PREFIX + sha256(androidId)
        } else {
            // Defensive fallback for unusual Android environments.
            UUID.randomUUID().toString()
        }

        prefs.edit().putString(INSTALLATION_ID_KEY, created).apply()
        return created
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }
}
