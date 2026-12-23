package git.touch.data

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class ThemeMode { DARK, LIGHT, SYSTEM }

/** Шифрование токена ключом из Android Keystore (AES-GCM). */
private object Crypto {
    private const val ALIAS = "gittouch_token_key"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    fun encrypt(plain: String): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        val iv = c.iv
        val ct = c.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv + ct, Base64.NO_WRAP)
    }

    fun decrypt(s: String): String? = try {
        val all = Base64.decode(s, Base64.NO_WRAP)
        val iv = all.copyOfRange(0, 12)
        val ct = all.copyOfRange(12, all.size)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        String(c.doFinal(ct), Charsets.UTF_8)
    } catch (e: Exception) {
        null
    }
}

object Session {
    private var prefs: SharedPreferences? = null

    var token by mutableStateOf<String?>(null)
        private set
    var me by mutableStateOf<User?>(null)
        private set
    var themeMode by mutableStateOf(ThemeMode.DARK)
        private set
    var dynamicColor by mutableStateOf(true)
        private set
    var wordWrap by mutableStateOf(true)
        private set

    fun init(ctx: Context) {
        val p = ctx.getSharedPreferences("gittouch", Context.MODE_PRIVATE)
        prefs = p
        token = p.getString("token", null)?.let { Crypto.decrypt(it) }
        themeMode = try {
            ThemeMode.valueOf(p.getString("theme", "DARK") ?: "DARK")
        } catch (e: Exception) {
            ThemeMode.DARK
        }
        dynamicColor = p.getBoolean("dynamic", true)
        wordWrap = p.getBoolean("word_wrap", true)
    }

    fun login(t: String, user: User) {
        prefs?.edit()?.putString("token", Crypto.encrypt(t))?.apply()
        token = t
        me = user
    }

    fun logout() {
        prefs?.edit()?.remove("token")?.apply()
        token = null
        me = null
    }

    fun onUnauthorized() = logout()

    suspend fun refreshMe() {
        me = Api.me()
    }

    fun updateMe(u: User) {
        me = u
    }

    fun setTheme(m: ThemeMode) {
        themeMode = m
        prefs?.edit()?.putString("theme", m.name)?.apply()
    }

    fun setDynamic(on: Boolean) {
        dynamicColor = on
        prefs?.edit()?.putBoolean("dynamic", on)?.apply()
    }

    fun updateWordWrap(on: Boolean) {
        wordWrap = on
        prefs?.edit()?.putBoolean("word_wrap", on)?.apply()
    }
}
