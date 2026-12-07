package gestaodeprojetos.alunos.cloud

import gestaodeprojetos.alunos.BuildConfig
import java.net.URI

/**
 * Configuração do projeto Supabase injetada em tempo de build via BuildConfig
 * (a partir de `local.properties` ou variáveis de ambiente no CI/CD).
 *
 * A chave `publishable`/`anon` é projetada para apps clientes e deve sempre operar
 * em conjunto com Row Level Security (RLS) restritivo no banco PostgreSQL.
 */
object SupabaseConfig {
    val SUPABASE_URL: String
        get() = BuildConfig.SUPABASE_URL.trim()

    val SUPABASE_ANON_KEY: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    fun isConfigured(): Boolean {
        val url = SUPABASE_URL
        val key = SUPABASE_ANON_KEY
        return isValidHttpsUrl(url) &&
            !url.contains("SEU_PROJETO") &&
            key.isNotBlank() &&
            !key.contains("SUA_CHAVE")
    }

    fun isValidHttpsUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("https://")) return false
        return try {
            val uri = URI(trimmed)
            uri.scheme.equals("https", ignoreCase = true) &&
                !uri.host.isNullOrBlank() &&
                uri.userInfo == null
        } catch (_: Exception) {
            false
        }
    }

    fun normalizedBaseUrl(): String {
        val trimmed = SUPABASE_URL
        require(isValidHttpsUrl(trimmed)) { "URL do Supabase inválida ou sem HTTPS." }
        return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    }

    /**
     * As chaves novas do Supabase (`sb_publishable_...`) NÃO são JWT e devem ser enviadas
     * apenas no header `apikey` (sem `Authorization: Bearer`). Já a chave legada `anon` (`eyJ...`)
     * é um JWT e pode ser enviada em ambos.
     */
    fun authorizationHeaderOrNull(): String? {
        val key = SUPABASE_ANON_KEY
        return if (key.isBlank() || key.startsWith("sb_")) null else "Bearer $key"
    }
}
