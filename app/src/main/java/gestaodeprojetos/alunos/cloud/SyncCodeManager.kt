package gestaodeprojetos.alunos.cloud

import android.content.Context
import androidx.core.content.edit
import java.security.SecureRandom
import java.util.Locale

object SyncCodeManager {
    private const val LEGACY_PREFS_NAME = "unifocus_cloud_prefs"
    private const val KEY_SYNC_CODE = "sync_code"
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    // Aceita códigos no padrão legado de 3 blocos (60 bits) e no novo padrão de 4 blocos (80 bits),
    // bloqueando caracteres especiais que poderiam causar injeção de filtro no PostgREST.
    private val SYNC_CODE_REGEX = Regex("^UF-([A-Z0-9]{4}-){2,3}[A-Z0-9]{4}$")
    private val UUID_REGEX = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

    private val random = SecureRandom()

    fun getSyncCode(context: Context): String {
        val storedSecure = SecureStorage.getString(context, KEY_SYNC_CODE)
        if (!storedSecure.isNullOrBlank() && isValid(storedSecure)) {
            return storedSecure
        }

        // Migração transparente de código legado em texto puro para armazenamento criptografado
        val legacyPrefs = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
        val legacyCode = legacyPrefs.getString(KEY_SYNC_CODE, null)
        if (!legacyCode.isNullOrBlank()) {
            val normalizedLegacy = normalize(legacyCode)
            legacyPrefs.edit { remove(KEY_SYNC_CODE) }
            if (isValid(normalizedLegacy)) {
                SecureStorage.putString(context, KEY_SYNC_CODE, normalizedLegacy)
                return normalizedLegacy
            }
        }

        val generated = generateNewCode()
        SecureStorage.putString(context, KEY_SYNC_CODE, generated)
        return generated
    }

    fun setSyncCode(context: Context, rawCode: String): String {
        val normalized = normalize(rawCode)
        require(isValid(normalized)) { "Formato de código de sincronização inválido." }
        SecureStorage.putString(context, KEY_SYNC_CODE, normalized)
        context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
            .edit { remove(KEY_SYNC_CODE) }
        return normalized
    }

    fun normalize(rawCode: String): String {
        return rawCode.trim().uppercase(Locale.US)
    }

    fun isValid(code: String): Boolean {
        return SYNC_CODE_REGEX.matches(normalize(code))
    }

    fun isValidRemoteId(remoteId: String?): Boolean {
        return !remoteId.isNullOrBlank() && UUID_REGEX.matches(remoteId.trim())
    }

    internal fun generateNewCode(): String {
        fun block(): String = (1..4).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")
        return "UF-${block()}-${block()}-${block()}-${block()}"
    }
}
