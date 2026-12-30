package id.ai.antaratask.data

import android.content.Context
import id.ai.antaratask.BuildConfig
import android.os.Build
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class TokenStore(context: Context) {
    private val appContext = context.applicationContext

    /** Always the production backend; the app never talks to a local server. */
    val serverUrl: String = BuildConfig.GTM_BASE_URL

    private val securePrefs by lazy {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appContext,
            "gtm_secure",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    var token: String?
        get() = runCatching { securePrefs.getString("token", null) }.getOrNull()
        set(value) {
            runCatching {
                if (value == null) securePrefs.edit().remove("token").apply()
                else securePrefs.edit().putString("token", value).apply()
            }
        }

    val deviceName: String
        get() = (Build.MANUFACTURER + " " + Build.MODEL).trim()

    fun clear() {
        token = null
    }
}
