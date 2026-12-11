package com.example.pos.network

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Persists the JWT and authenticated user identity in
 * EncryptedSharedPreferences (AES256-GCM, keyed by Android Keystore).
 *
 * Why not plain SharedPreferences: the JWT grants full API access for its
 * lifetime (15 minutes per the backend's current setting). Plaintext
 * SharedPreferences are readable by root, by adb backup (allowBackup=true),
 * and by any tool with filesystem access. EncryptedSharedPreferences ties the
 * decryption key to the device's Keystore, so a stolen file is useless
 * off-device.
 *
 * On any HTTP 401 response, [ApiClient]'s interceptor MUST call [clear] and
 * route the user back to the login screen. There is no "silent retry" on 401 —
 * that would mask token expiry from the cashier.
 */
object TokenStore {

    private const val PREFS_NAME = "novex_secure_prefs"
    private const val KEY_TOKEN = "jwt_token"
    private const val KEY_EMPLOYEE_ID = "employee_id"
    private const val KEY_EMPLOYEE_NAME = "employee_name"
    private const val KEY_EMPLOYEE_ROLE = "employee_role"
    private const val KEY_EXPIRES_AT = "expires_at_iso"

    @Volatile
    private var prefs: SharedPreferences? = null

    private fun getPrefs(context: Context): SharedPreferences {
        prefs?.let { return it }
        synchronized(this) {
            prefs?.let { return it }
            val masterKey = MasterKey.Builder(context.applicationContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            val created = EncryptedSharedPreferences.create(
                context.applicationContext,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            prefs = created
            return created
        }
    }

    data class Identity(
        val token: String,
        val employeeId: Long,
        val name: String,
        val role: String,
        val expiresAtIso: String
    )

    fun save(context: Context, identity: Identity) {
        getPrefs(context).edit()
            .putString(KEY_TOKEN, identity.token)
            .putLong(KEY_EMPLOYEE_ID, identity.employeeId)
            .putString(KEY_EMPLOYEE_NAME, identity.name)
            .putString(KEY_EMPLOYEE_ROLE, identity.role)
            .putString(KEY_EXPIRES_AT, identity.expiresAtIso)
            .apply()
    }

    fun token(context: Context): String? =
        getPrefs(context).getString(KEY_TOKEN, null)

    fun identity(context: Context): Identity? {
        val p = getPrefs(context)
        val token = p.getString(KEY_TOKEN, null) ?: return null
        val id = p.getLong(KEY_EMPLOYEE_ID, -1L)
        val name = p.getString(KEY_EMPLOYEE_NAME, null) ?: return null
        val role = p.getString(KEY_EMPLOYEE_ROLE, null) ?: return null
        val expiresAt = p.getString(KEY_EXPIRES_AT, null) ?: return null
        if (id < 0) return null
        return Identity(token, id, name, role, expiresAt)
    }

    fun isAuthenticated(context: Context): Boolean =
        !token(context).isNullOrBlank()

    fun clear(context: Context) {
        getPrefs(context).edit().clear().apply()
    }
}
