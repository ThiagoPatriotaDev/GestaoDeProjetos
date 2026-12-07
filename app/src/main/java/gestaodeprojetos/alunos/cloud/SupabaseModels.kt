package gestaodeprojetos.alunos.cloud

import com.google.gson.annotations.SerializedName
import gestaodeprojetos.alunos.model.Project

object ProjectFieldLimits {
    const val MAX_NOME = 120
    const val MAX_DISCIPLINA = 120
    const val MAX_DATE = 10
    const val MAX_DIA_ESTUDO = 120
    const val MAX_TIME = 5
    const val MAX_OBSERVACOES = 2000
}

data class SupabaseProjectPayload(
    @SerializedName("sync_code")
    val syncCode: String,
    @SerializedName("nome")
    val nome: String,
    @SerializedName("disciplina")
    val disciplina: String,
    @SerializedName("data_inicio")
    val dataInicio: String,
    @SerializedName("data_entrega")
    val dataEntrega: String,
    @SerializedName("dia_estudo")
    val diaEstudo: String,
    @SerializedName("horario_inicio")
    val horarioInicio: String,
    @SerializedName("horario_termino")
    val horarioTermino: String,
    @SerializedName("observacoes")
    val observacoes: String,
    @SerializedName("is_completed")
    val isCompleted: Boolean
)

data class SupabaseProjectDto(
    @SerializedName("id")
    val id: String,
    @SerializedName("sync_code")
    val syncCode: String? = null,
    @SerializedName("nome")
    val nome: String = "",
    @SerializedName("disciplina")
    val disciplina: String = "",
    @SerializedName("data_inicio")
    val dataInicio: String = "",
    @SerializedName("data_entrega")
    val dataEntrega: String = "",
    @SerializedName("dia_estudo")
    val diaEstudo: String = "",
    @SerializedName("horario_inicio")
    val horarioInicio: String = "",
    @SerializedName("horario_termino")
    val horarioTermino: String = "",
    @SerializedName("observacoes")
    val observacoes: String = "",
    @SerializedName("is_completed")
    val isCompleted: Boolean = false
)

fun Project.toSupabasePayload(syncCode: String): SupabaseProjectPayload {
    return SupabaseProjectPayload(
        syncCode = SyncCodeManager.normalize(syncCode),
        nome = nome.trim().take(ProjectFieldLimits.MAX_NOME),
        disciplina = disciplina.trim().take(ProjectFieldLimits.MAX_DISCIPLINA),
        dataInicio = dataInicio.trim().take(ProjectFieldLimits.MAX_DATE),
        dataEntrega = dataEntrega.trim().take(ProjectFieldLimits.MAX_DATE),
        diaEstudo = diaEstudo.trim().take(ProjectFieldLimits.MAX_DIA_ESTUDO),
        horarioInicio = horarioInicio.trim().take(ProjectFieldLimits.MAX_TIME),
        horarioTermino = horarioTermino.trim().take(ProjectFieldLimits.MAX_TIME),
        observacoes = observacoes.trim().take(ProjectFieldLimits.MAX_OBSERVACOES),
        isCompleted = isCompleted
    )
}

fun SupabaseProjectDto.toLocalProject(existingLocalId: Long = 0L): Project {
    return Project(
        id = existingLocalId,
        nome = nome.trim().take(ProjectFieldLimits.MAX_NOME),
        disciplina = disciplina.trim().take(ProjectFieldLimits.MAX_DISCIPLINA),
        dataInicio = dataInicio.trim().take(ProjectFieldLimits.MAX_DATE),
        dataEntrega = dataEntrega.trim().take(ProjectFieldLimits.MAX_DATE),
        diaEstudo = diaEstudo.trim().take(ProjectFieldLimits.MAX_DIA_ESTUDO),
        horarioInicio = horarioInicio.trim().take(ProjectFieldLimits.MAX_TIME),
        horarioTermino = horarioTermino.trim().take(ProjectFieldLimits.MAX_TIME),
        observacoes = observacoes.trim().take(ProjectFieldLimits.MAX_OBSERVACOES),
        isCompleted = isCompleted,
        remoteId = id.takeIf { SyncCodeManager.isValidRemoteId(it) },
        isSynced = true
    )
}
