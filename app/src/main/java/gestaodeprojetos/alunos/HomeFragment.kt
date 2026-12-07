package gestaodeprojetos.alunos

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import gestaodeprojetos.alunos.cloud.SupabaseBackupRepository
import gestaodeprojetos.alunos.cloud.SupabaseConfig
import gestaodeprojetos.alunos.cloud.SyncCodeManager
import gestaodeprojetos.alunos.db.AppDatabase
import gestaodeprojetos.alunos.model.Project
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

class HomeFragment : Fragment() {

    private lateinit var containerProjetos: LinearLayout
    private lateinit var emptyProjects: LinearLayout
    private val database by lazy { AppDatabase.getDatabase(requireContext()) }
    private val backupRepository by lazy { SupabaseBackupRepository(requireContext()) }
    private var todosProjetos = emptyList<Project>()
    private var mostrarConcluidos = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_home, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        containerProjetos = view.findViewById(R.id.containerProjetos)
        emptyProjects = view.findViewById(R.id.emptyProjects)

        view.findViewById<View>(R.id.btnCloudBackup).setOnClickListener {
            abrirDialogoBackupNuvem()
        }
        val btnNovo = view.findViewById<Button>(R.id.btnNovoProjeto)
        btnNovo.setOnClickListener {
            (activity as? ProjectNavigator)?.openForm()
        }

        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
            val navBars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            val baseMargin = (28 * resources.displayMetrics.density).toInt()
            (btnNovo.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                lp.bottomMargin = baseMargin + navBars.bottom
                btnNovo.layoutParams = lp
            }
            insets
        }

        view.findViewById<Button>(R.id.btnEmAndamento).setOnClickListener {
            mostrarConcluidos = false
            atualizarInterface()
        }
        view.findViewById<Button>(R.id.btnFinalizados).setOnClickListener {
            mostrarConcluidos = true
            atualizarInterface()
        }

        // A tela e os indicadores acompanham as mudanças reais no Room.
        viewLifecycleOwner.lifecycleScope.launch {
            database.projectDao().getAll().collect { projetos ->
                todosProjetos = projetos
                atualizarInterface()
            }
        }

        // Sincronização silenciosa ao abrir o app quando o Supabase está configurado.
        if (SupabaseConfig.isConfigured()) {
            viewLifecycleOwner.lifecycleScope.launch {
                backupRepository.syncAll()
            }
        }
    }

    private fun abrirDialogoBackupNuvem() {
        val ctx = context ?: return
        val codigoAtual = backupRepository.getSyncCode()
        val total = todosProjetos.size
        val sincronizados = todosProjetos.count { it.isSynced }
        val statusConfig = if (SupabaseConfig.isConfigured()) {
            "Conectado à nuvem\nProjetos sincronizados: $sincronizados de $total"
        } else {
            "Sincronização na nuvem indisponível no momento."
        }

        val mensagem = buildString {
            append(statusConfig)
            append("\n\nSeu código privado de sincronização:\n")
            append(codigoAtual)
            append("\n\nGuarde esse código com segurança e não o compartilhe. Use-o em outro aparelho para restaurar seus projetos.")
        }

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Backup na Nuvem")
            .setMessage(mensagem)
            .setPositiveButton("Sincronizar agora") { _, _ ->
                executarSincronizacaoManual()
            }
            .setNeutralButton("Copiar código") { _, _ ->
                val clipboard = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = ClipData.newPlainText("Código UniFocus", codigoAtual).apply {
                    description.extras = PersistableBundle().apply {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                        } else {
                            putBoolean("android.content.extra.IS_SENSITIVE", true)
                        }
                    }
                }
                clipboard.setPrimaryClip(clip)
                Toast.makeText(ctx, "Código de sincronização copiado.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Restaurar código") { _, _ ->
                abrirDialogoTrocarCodigo()
            }
            .show()
    }

    private fun abrirDialogoTrocarCodigo() {
        val ctx = context ?: return
        val paddingPx = (20 * resources.displayMetrics.density).toInt()
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(paddingPx, paddingPx / 2, paddingPx, 0)
        }
        val input = EditText(ctx).apply {
            hint = "Ex.: UF-4K8M-9P2A-7X3Q-2B5N"
            setText(backupRepository.getSyncCode())
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            setSelection(text.length)
        }
        container.addView(input)

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Restaurar projetos da nuvem")
            .setMessage("Informe o código privado de sincronização usado no outro aparelho:")
            .setView(container)
            .setPositiveButton("Restaurar") { _, _ ->
                val digitado = input.text.toString()
                if (!SyncCodeManager.isValid(digitado)) {
                    Toast.makeText(
                        ctx,
                        "Código inválido. Use o formato UF-XXXX-XXXX-XXXX.",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    backupRepository.setSyncCode(digitado)
                    executarSincronizacaoManual()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun executarSincronizacaoManual() {
        val ctx = context ?: return
        Toast.makeText(ctx, "Sincronizando com a nuvem…", Toast.LENGTH_SHORT).show()
        viewLifecycleOwner.lifecycleScope.launch {
            val result = backupRepository.syncAll()
            val feedback = when {
                !result.configured -> "Sincronização na nuvem indisponível no momento."
                result.errorMessage != null -> result.errorMessage
                result.uploaded == 0 && result.restored == 0 -> "Tudo já está sincronizado com a nuvem!"
                else -> "Backup concluído: ${result.uploaded} enviado(s) e ${result.restored} restaurado(s)."
            }
            context?.let {
                Toast.makeText(it, feedback, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun atualizarInterface() {
        val root = view ?: return
        val ativos = todosProjetos.filterNot { it.isCompleted }
        val concluidos = todosProjetos.filter { it.isCompleted }
        val total = todosProjetos.size
        val urgentes = ativos.count { projeto ->
            val dias = diasAteEntrega(projeto.dataEntrega)
            dias != null && dias <= 3L
        }

        root.findViewById<TextView>(R.id.tvTotalProjetos).text = total.toString()
        root.findViewById<TextView>(R.id.tvAtivosDashboard).text = ativos.size.toString()
        root.findViewById<TextView>(R.id.tvConcluidosDashboard).text = concluidos.size.toString()
        root.findViewById<TextView>(R.id.tvPrazosDashboard).text = urgentes.toString()
        root.findViewById<ProgressBar>(R.id.progressoProjetos).progress =
            if (total == 0) 0 else (concluidos.size * 100) / total

        val buttonActive = root.findViewById<MaterialButton>(R.id.btnEmAndamento)
        val buttonDone = root.findViewById<MaterialButton>(R.id.btnFinalizados)
        estilizarFiltro(buttonActive, !mostrarConcluidos)
        estilizarFiltro(buttonDone, mostrarConcluidos)

        val projetos = if (mostrarConcluidos) {
            concluidos.sortedByDescending { it.id }
        } else {
            ativos.sortedWith(compareBy<Project> { millisEntrega(it.dataEntrega) ?: Long.MAX_VALUE }.thenByDescending { it.id })
        }

        root.findViewById<TextView>(R.id.tvSectionHint).text = if (mostrarConcluidos) {
            "Confira tudo o que você já conquistou."
        } else {
            "${ativos.size} ${if (ativos.size == 1) "projeto ativo" else "projetos ativos"} para acompanhar."
        }
        emptyProjects.visibility = if (projetos.isEmpty()) View.VISIBLE else View.GONE
        root.findViewById<TextView>(R.id.tvEmptyTitle).text = if (mostrarConcluidos) {
            getString(R.string.empty_finished)
        } else {
            getString(R.string.empty_active)
        }
        root.findViewById<TextView>(R.id.tvEmptyDescription).text = if (mostrarConcluidos) {
            "Quando você concluir um projeto, ele aparecerá aqui."
        } else {
            "Seu próximo grande projeto começa no botão abaixo."
        }

        containerProjetos.removeAllViews()
        projetos.forEach(::adicionarProjetoAoLayout)
    }

    private fun estilizarFiltro(button: MaterialButton, selecionado: Boolean) {
        val ctx = context ?: return
        button.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(ctx, if (selecionado) R.color.brand else R.color.white)
        )
        button.setTextColor(ContextCompat.getColor(ctx, if (selecionado) R.color.white else R.color.ink_secondary))
        button.strokeWidth = if (selecionado) 0 else (resources.displayMetrics.density + 0.5f).toInt()
        button.strokeColor = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.card_border))
    }

    private fun adicionarProjetoAoLayout(projeto: Project) {
        val ctx = context ?: return
        val itemView = LayoutInflater.from(ctx).inflate(R.layout.item_project, containerProjetos, false)
        itemView.findViewById<TextView>(R.id.tvNomeProjeto).text = projeto.nome
        itemView.findViewById<TextView>(R.id.tvDisciplina).text =
            projeto.disciplina.ifBlank { "Sem disciplina informada" }
        itemView.findViewById<TextView>(R.id.tvProjectMonogram).text =
            projeto.nome.trim().take(1).uppercase(Locale.getDefault()).ifEmpty { "P" }
        itemView.findViewById<TextView>(R.id.tvEntrega).text =
            if (projeto.dataEntrega.isBlank()) "Sem prazo definido" else "Entrega: ${projeto.dataEntrega}"

        val status = itemView.findViewById<TextView>(R.id.tvStatusProjeto)
        val dias = diasAteEntrega(projeto.dataEntrega)
        when {
            projeto.isCompleted -> {
                status.text = getString(R.string.done)
                status.setBackgroundResource(R.drawable.bg_status_done)
                status.setTextColor(ContextCompat.getColor(ctx, R.color.mint))
            }
            dias != null && dias < 0 -> {
                status.text = getString(R.string.late)
                status.setBackgroundResource(R.drawable.bg_status_late)
                status.setTextColor(ContextCompat.getColor(ctx, R.color.red))
            }
            dias != null && dias <= 3 -> {
                status.text = getString(R.string.soon)
                status.setBackgroundResource(R.drawable.bg_status_soon)
                status.setTextColor(ContextCompat.getColor(ctx, R.color.orange))
            }
            else -> {
                status.text = getString(R.string.ongoing)
                status.setBackgroundResource(R.drawable.bg_status_active)
                status.setTextColor(ContextCompat.getColor(ctx, R.color.brand_dark))
            }
        }

        val detalhes = itemView.findViewById<Button>(R.id.btnVerDetalhes)
        detalhes.setOnClickListener {
            (activity as? ProjectNavigator)?.openDetail(projeto)
        }
        // O cartão inteiro abre detalhes; os botões mantêm ações próprias.
        itemView.setOnClickListener { detalhes.performClick() }

        itemView.findViewById<MaterialButton>(R.id.btnConcluido).apply {
            text = if (projeto.isCompleted) getString(R.string.reopen) else getString(R.string.concluido)
            setOnClickListener {
                viewLifecycleOwner.lifecycleScope.launch {
                    backupRepository.updateAndBackup(projeto.copy(isCompleted = !projeto.isCompleted))
                }
            }
        }
        containerProjetos.addView(itemView)
    }

    private fun millisEntrega(data: String): Long? = try {
        val format = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")).apply { isLenient = false }
        if (data.isBlank()) null else format.parse(data)?.time
    } catch (_: Exception) {
        null
    }

    private fun diasAteEntrega(data: String): Long? {
        val entrega = millisEntrega(data) ?: return null
        val hoje = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return TimeUnit.MILLISECONDS.toDays(entrega - hoje)
    }
}
