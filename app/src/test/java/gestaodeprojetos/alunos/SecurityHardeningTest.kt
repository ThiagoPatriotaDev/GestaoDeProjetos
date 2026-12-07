package gestaodeprojetos.alunos

import gestaodeprojetos.alunos.cloud.ProjectFieldLimits
import gestaodeprojetos.alunos.cloud.SupabaseConfig
import gestaodeprojetos.alunos.cloud.SyncCodeManager
import gestaodeprojetos.alunos.cloud.toSupabasePayload
import gestaodeprojetos.alunos.model.Project
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityHardeningTest {

    @Test
    fun syncCodeAcceptsValid3And4BlockFormatsAndNormalizes() {
        assertTrue(SyncCodeManager.isValid("UF-4K8M-9P2A-7X3Q"))
        assertTrue(SyncCodeManager.isValid("uf-4k8m-9p2a-7x3q-2b5n"))
        assertTrue(SyncCodeManager.isValid("  UF-ABCD-1234-WXYZ  "))
        assertEquals("UF-4K8M-9P2A-7X3Q", SyncCodeManager.normalize("  uf-4k8m-9p2a-7x3q "))
    }

    @Test
    fun syncCodeRejectsWeakCodesAndPostgrestInjectionAttempts() {
        assertFalse(SyncCodeManager.isValid(""))
        assertFalse(SyncCodeManager.isValid("123456"))
        assertFalse(SyncCodeManager.isValid("UF-1234"))
        assertFalse(SyncCodeManager.isValid("UF-ABCD-1234-WXYZ,or(id.neq.0)"))
        assertFalse(SyncCodeManager.isValid("UF-ABCD-1234-WX*Z"))
        assertFalse(SyncCodeManager.isValid("UF-ABCD-1234-WXYZ;DROP"))
        assertFalse(SyncCodeManager.isValid("UF-ABCD-1234-WXYZ\nInjected"))
    }

    @Test
    fun generatedSyncCodeMatchesHardened4BlockFormat() {
        val code = SyncCodeManager.generateNewCode()
        assertTrue(SyncCodeManager.isValid(code))
        assertEquals(22, code.length) // UF-XXXX-XXXX-XXXX-XXXX
    }

    @Test
    fun remoteIdValidatesStrictUuidOnly() {
        assertTrue(SyncCodeManager.isValidRemoteId("550e8400-e29b-41d4-a716-446655440000"))
        assertFalse(SyncCodeManager.isValidRemoteId(null))
        assertFalse(SyncCodeManager.isValidRemoteId(""))
        assertFalse(SyncCodeManager.isValidRemoteId("550e8400-e29b-41d4-a716-446655440000,or(id.neq.0)"))
        assertFalse(SyncCodeManager.isValidRemoteId("not-a-uuid"))
    }

    @Test
    fun supabaseUrlRequiresStrictHttpsWithoutCredentials() {
        assertTrue(SupabaseConfig.isValidHttpsUrl("https://exemplo.supabase.co/"))
        assertTrue(SupabaseConfig.isValidHttpsUrl("https://exemplo.supabase.co"))
        assertFalse(SupabaseConfig.isValidHttpsUrl("http://exemplo.supabase.co/"))
        assertFalse(SupabaseConfig.isValidHttpsUrl("https://user:pass@exemplo.supabase.co/"))
        assertFalse(SupabaseConfig.isValidHttpsUrl("https://"))
        assertFalse(SupabaseConfig.isValidHttpsUrl(""))
    }

    @Test
    fun payloadEnforcesMaximumFieldLengths() {
        val hugeProject = Project(
            nome = "A".repeat(500),
            disciplina = "B".repeat(500),
            dataInicio = "01/01/2026EXTRA",
            dataEntrega = "31/12/2026EXTRA",
            diaEstudo = "C".repeat(500),
            horarioInicio = "08:00EXTRA",
            horarioTermino = "10:00EXTRA",
            observacoes = "D".repeat(5000)
        )

        val payload = hugeProject.toSupabasePayload("uf-4k8m-9p2a-7x3q")
        assertEquals("UF-4K8M-9P2A-7X3Q", payload.syncCode)
        assertEquals(ProjectFieldLimits.MAX_NOME, payload.nome.length)
        assertEquals(ProjectFieldLimits.MAX_DISCIPLINA, payload.disciplina.length)
        assertEquals(ProjectFieldLimits.MAX_DATE, payload.dataInicio.length)
        assertEquals(ProjectFieldLimits.MAX_DATE, payload.dataEntrega.length)
        assertEquals(ProjectFieldLimits.MAX_DIA_ESTUDO, payload.diaEstudo.length)
        assertEquals(ProjectFieldLimits.MAX_TIME, payload.horarioInicio.length)
        assertEquals(ProjectFieldLimits.MAX_TIME, payload.horarioTermino.length)
        assertEquals(ProjectFieldLimits.MAX_OBSERVACOES, payload.observacoes.length)
    }
}
