package id.sch.smkn2subang.absensi.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import id.sch.smkn2subang.absensi.BuildConfig
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.first

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "absensi_session",
)

/**
 * Menyimpan sesi dan pengaturan lokal di DataStore.
 *
 * Token sesi dienkripsi AES-GCM dengan kunci Android Keystore (kunci tidak
 * pernah meninggalkan perangkat). Password tidak pernah disimpan. Profil
 * dasar (nama/NIT/kelas) disimpan apa adanya untuk tampilan; data resmi
 * tetap dimuat ulang dari API.
 */
class SessionStore(private val context: Context) {

    private object Keys {
        val tokenCipher = stringPreferencesKey("token_cipher")
        val tokenIv = stringPreferencesKey("token_iv")
        val userId = stringPreferencesKey("user_id")
        val nit = stringPreferencesKey("nit")
        val name = stringPreferencesKey("name")
        val role = stringPreferencesKey("role")
        val className = stringPreferencesKey("class_name")
        val mustChangePassword = booleanPreferencesKey("must_change_password")
        val baseUrl = stringPreferencesKey("base_url")
        val schoolLatitude = stringPreferencesKey("school_latitude")
        val schoolLongitude = stringPreferencesKey("school_longitude")
    }

    suspend fun loadSession(): Session? {
        val prefs = context.dataStore.data.first()
        val cipherText = prefs[Keys.tokenCipher] ?: return null
        val iv = prefs[Keys.tokenIv] ?: return null
        val token = try {
            decrypt(cipherText, iv)
        } catch (e: Exception) {
            // Kunci berubah/rusak: anggap belum login, jangan tampilkan error mentah.
            return null
        }
        return Session(
            token = token,
            user = UserProfile(
                id = prefs[Keys.userId] ?: "",
                nit = prefs[Keys.nit] ?: "",
                name = prefs[Keys.name] ?: "Taruna",
                role = prefs[Keys.role] ?: "taruna",
                className = prefs[Keys.className],
                mustChangePassword = prefs[Keys.mustChangePassword] ?: false,
            ),
        )
    }

    suspend fun saveSession(session: Session) {
        val (cipherText, iv) = encrypt(session.token)
        context.dataStore.edit { prefs ->
            prefs[Keys.tokenCipher] = cipherText
            prefs[Keys.tokenIv] = iv
            prefs[Keys.userId] = session.user.id
            prefs[Keys.nit] = session.user.nit
            prefs[Keys.name] = session.user.name
            prefs[Keys.role] = session.user.role
            val className = session.user.className
            if (className == null) prefs.remove(Keys.className)
            else prefs[Keys.className] = className
            prefs[Keys.mustChangePassword] = session.user.mustChangePassword
        }
    }

    suspend fun updateMustChangePassword(value: Boolean) {
        context.dataStore.edit { prefs -> prefs[Keys.mustChangePassword] = value }
    }

    /** Keluar: hapus token & profil, pertahankan alamat server lokal. */
    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.tokenCipher)
            prefs.remove(Keys.tokenIv)
            prefs.remove(Keys.userId)
            prefs.remove(Keys.nit)
            prefs.remove(Keys.name)
            prefs.remove(Keys.role)
            prefs.remove(Keys.className)
            prefs.remove(Keys.mustChangePassword)
        }
    }

    suspend fun loadLocalSettings(): LocalSettings {
        val prefs = context.dataStore.data.first()
        return LocalSettings(
            baseUrl = prefs[Keys.baseUrl]?.takeIf { it.isNotBlank() }
                ?: BuildConfig.API_BASE_URL,
            schoolLatitude = prefs[Keys.schoolLatitude]?.toDoubleOrNull(),
            schoolLongitude = prefs[Keys.schoolLongitude]?.toDoubleOrNull(),
        )
    }

    suspend fun saveLocalSettings(settings: LocalSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.baseUrl] = settings.baseUrl.trim().trimEnd('/')
            val lat = settings.schoolLatitude
            val lng = settings.schoolLongitude
            if (lat == null) prefs.remove(Keys.schoolLatitude)
            else prefs[Keys.schoolLatitude] = lat.toString()
            if (lng == null) prefs.remove(Keys.schoolLongitude)
            else prefs[Keys.schoolLongitude] = lng.toString()
        }
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let {
            return it.secretKey
        }
        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore",
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: String): Pair<String, String> {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val cipherBytes = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipherBytes, Base64.NO_WRAP) to
            Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
    }

    private fun decrypt(cipherText: String, iv: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            secretKey(),
            GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)),
        )
        val plainBytes = cipher.doFinal(Base64.decode(cipherText, Base64.NO_WRAP))
        return String(plainBytes, Charsets.UTF_8)
    }

    private companion object {
        const val KEY_ALIAS = "absensi_token_key"
    }
}
