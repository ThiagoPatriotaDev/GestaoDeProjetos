package gestaodeprojetos.alunos

import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import gestaodeprojetos.alunos.calendar.CalendarIntentHelper
import gestaodeprojetos.alunos.cloud.CloudSyncOutcome
import gestaodeprojetos.alunos.cloud.SupabaseBackupRepository
import gestaodeprojetos.alunos.db.AppDatabase
import gestaodeprojetos.alunos.model.Project
import kotlinx.coroutines.launch

class DetailFragment : Fragment() {

    private val database by lazy { AppDatabase.getDatabase(requireContext()) }
    private val backupRepository by lazy { SupabaseBackupRepository(requireContext()) }
    private lateinit var tvDetailCloudStatus: TextView
    private var projetoAtual: Project? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_detail, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        tvDetailCloudStatus = view.findViewById(R.id.tvDetailCloudStatus)

        val projetoArgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arguments?.getSerializable(ARG_PROJECT, Project::class.java)
        } else {
            @Suppress("DEPRECATION")
            arguments?.getSerializable(ARG_PROJECT) as? Project
        }

        view.findViewById<View>(R.id.tvBackDetail).setOnClickListener { voltar() }

        projetoArgs?.let { inicial ->
            projetoAtual = inicial
            preencherDetalhes(view, inicial)

            viewLifecycleOwner.lifecycleScope.launch {
                val atualizado = database.projectDao().getById(inicial.id)
                if (atualizado != null) {
                    projetoAtual = atualizado
                    preencherDetalhes(view, atualizado)
                }
            }
        }

        view.findViewById<View>(R.id.rowCloudStatus).setOnClickListener {
            val projeto = projetoAtual ?: return@setOnClickListener
            if (!projeto.isSynced) {
                sincronizarProjetoNaNuvem(view, projeto)
            } else {
                Toast.makeText(context, "Este projeto já está salvo na nuvem (Supabase).", Toast.LENGTH_SHORT).show()
            }
        }

        view.findViewById<Button>(R.id.btnAdicionarCalendario).setOnClickListener {
            val projeto = projetoAtual ?: return@setOnClickListener
            val ctx = context ?: return@setOnClickListener
            val abriu = CalendarIntentHelper.openCalendarInsert(ctx, projeto)
            if (!abriu) {
                Toast.makeText(ctx, getString(R.string.no_calendar_app), Toast.LENGTH_LONG).show()
            }
        }

        view.findViewById<Button>(R.id.btnVoltar).setOnClickListener {
            voltar()
        }

        val detailActions = view.findViewById<View>(R.id.detailActions)
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
            val navBars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            val basePadding = (28 * resources.displayMetrics.density).toInt()
            detailActions?.setPadding(
                detailActions.paddingLeft,
                detailActions.paddingTop,
                detailActions.paddingRight,
                basePadding + navBars.bottom
            )
            insets
        }
    }

    private fun voltar() {
        (activity as? ProjectNavigator)?.goBack() ?: parentFragmentManager.popBackStack()
    }

    private fun preencherDetalhes(root: View, projeto: Project) {
        val ctx = context ?: return
        root.findViewById<TextView>(R.id.tvDetailStatus).text =
            if (projeto.isCompleted) "FINALIZADO" else "EM ANDAMENTO"
        root.findViewById<TextView>(R.id.tvDetailNomeProjeto).text = projeto.nome
        root.findViewById<TextView>(R.id.tvDetailDisciplinaTitle).text =
            getString(R.string.label_disciplina, projeto.disciplina.ifBlank { "Sem disciplina" })

        root.findViewById<TextView>(R.id.tvDetailProjetoValue).text = projeto.nome
        root.findViewById<TextView>(R.id.tvDetailDisciplinaValue).text =
            projeto.disciplina.ifBlank { "Não informada" }
        root.findViewById<TextView>(R.id.tvDetailInicioValue).text =
            projeto.dataInicio.ifBlank { "Não informada" }
        root.findViewById<TextView>(R.id.tvDetailEntregaValue).text =
            projeto.dataEntrega.ifBlank { "Não informada" }
        root.findViewById<TextView>(R.id.tvDetailDiaEstudoValue).text = projeto.diaEstudo
        root.findViewById<TextView>(R.id.tvDetailHorarioValue).text =
            if (projeto.horarioInicio.isBlank() && projeto.horarioTermino.isBlank()) {
                "Não informado"
            } else {
                "${projeto.horarioInicio} - ${projeto.horarioTermino}"
            }

        root.findViewById<TextView>(R.id.tvDetailObservacoes).text =
            projeto.observacoes.ifEmpty { getString(R.string.no_observations) }

        if (projeto.isSynced) {
            tvDetailCloudStatus.text = getString(R.string.cloud_synced)
            tvDetailCloudStatus.setTextColor(ContextCompat.getColor(ctx, R.color.mint))
        } else {
            tvDetailCloudStatus.text = getString(R.string.cloud_not_synced)
            tvDetailCloudStatus.setTextColor(ContextCompat.getColor(ctx, R.color.brand))
        }
    }

    private fun sincronizarProjetoNaNuvem(root: View, projeto: Project) {
        val ctx = context ?: return
        tvDetailCloudStatus.text = getString(R.string.cloud_syncing)
        tvDetailCloudStatus.setTextColor(ContextCompat.getColor(ctx, R.color.ink_secondary))

        viewLifecycleOwner.lifecycleScope.launch {
            val outcome = backupRepository.updateAndBackup(projeto)
            val currentContext = context ?: return@launch
            when (outcome) {
                is CloudSyncOutcome.Synced -> {
                    projetoAtual = outcome.project
                    preencherDetalhes(root, outcome.project)
                    Toast.makeText(
                        currentContext,
                        "Projeto sincronizado no Supabase!",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                is CloudSyncOutcome.NotConfigured -> {
                    preencherDetalhes(root, outcome.project)
                    Toast.makeText(
                        currentContext,
                        "Configure SUPABASE_URL e SUPABASE_ANON_KEY em SupabaseConfig.kt.",
                        Toast.LENGTH_LONG
                    ).show()
                }

                is CloudSyncOutcome.Error -> {
                    preencherDetalhes(root, outcome.project)
                    Toast.makeText(currentContext, outcome.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    companion object {
        private const val ARG_PROJECT = "arg_project"

        fun newInstance(project: Project): DetailFragment {
            return DetailFragment().apply {
                arguments = Bundle().apply {
                    putSerializable(ARG_PROJECT, project)
                }
            }
        }
    }
}
