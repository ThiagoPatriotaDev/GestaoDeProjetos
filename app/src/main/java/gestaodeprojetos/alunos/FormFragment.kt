package gestaodeprojetos.alunos

import android.annotation.SuppressLint
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.switchmaterial.SwitchMaterial
import gestaodeprojetos.alunos.calendar.CalendarIntentHelper
import gestaodeprojetos.alunos.cloud.CloudSyncOutcome
import gestaodeprojetos.alunos.cloud.ProjectFieldLimits
import gestaodeprojetos.alunos.cloud.SupabaseBackupRepository
import gestaodeprojetos.alunos.model.Project
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class FormFragment : Fragment() {

    private val backupRepository by lazy { SupabaseBackupRepository(requireContext()) }
    private lateinit var btnSalvar: Button
    private lateinit var btnCancelar: Button
    private lateinit var swAbrirCalendario: SwitchMaterial

    private val diasDaSemana = arrayOf(
        "Segunda-feira",
        "Terça-feira",
        "Quarta-feira",
        "Quinta-feira",
        "Sexta-feira",
        "Sábado",
        "Domingo"
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_form, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        btnSalvar = view.findViewById(R.id.btnSalvar)
        btnCancelar = view.findViewById(R.id.btnCancelar)
        swAbrirCalendario = view.findViewById(R.id.swAbrirCalendario)

        val etDataInicio = view.findViewById<EditText>(R.id.etDataInicio)
        val etDataEntrega = view.findViewById<EditText>(R.id.etDataEntrega)
        val etHorarioInicio = view.findViewById<EditText>(R.id.etHorarioInicio)
        val etHorarioTermino = view.findViewById<EditText>(R.id.etHorarioTermino)
        val etDiaEstudo = view.findViewById<EditText>(R.id.etDiaEstudo)

        if (etDiaEstudo.text.isNullOrBlank()) {
            etDiaEstudo.setText("Segunda-feira")
        }
        etDiaEstudo.setOnClickListener {
            mostrarDialogoDiasEstudo(etDiaEstudo)
        }

        setupDateAndTimePickers(etDataInicio, etDataEntrega, etHorarioInicio, etHorarioTermino)
        setupMasks(view)

        view.findViewById<View>(R.id.tvBackForm).setOnClickListener {
            voltar()
        }

        btnSalvar.setOnClickListener {
            salvarProjeto()
        }

        btnCancelar.setOnClickListener {
            voltar()
        }

        val formActions = view.findViewById<View>(R.id.formActions)
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(view) { _, insets ->
            val navBars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            val basePadding = (28 * resources.displayMetrics.density).toInt()
            formActions?.setPadding(
                formActions.paddingLeft,
                formActions.paddingTop,
                formActions.paddingRight,
                basePadding + navBars.bottom
            )
            insets
        }
    }

    private fun setupDateAndTimePickers(
        etDataInicio: EditText,
        etDataEntrega: EditText,
        etHorarioInicio: EditText,
        etHorarioTermino: EditText
    ) {
        etDataInicio.setupIconClickListener {
            mostrarDatePicker(etDataInicio)
        }
        etDataEntrega.setupIconClickListener {
            mostrarDatePicker(etDataEntrega, minDateFrom = etDataInicio)
        }
        etHorarioInicio.setupIconClickListener {
            mostrarTimePicker(etHorarioInicio)
        }
        etHorarioTermino.setupIconClickListener {
            mostrarTimePicker(etHorarioTermino)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun EditText.setupIconClickListener(onIconClick: () -> Unit) {
        var isTouchingIcon = false

        setOnTouchListener { v, event ->
            val drawable = compoundDrawablesRelative[0] ?: compoundDrawables[0]
            val extraTolerance = (24 * resources.displayMetrics.density).toInt()
            val isRtl = layoutDirection == View.LAYOUT_DIRECTION_RTL
            val isInsideIcon = if (drawable != null) {
                if (!isRtl) {
                    event.x <= (paddingStart + drawable.intrinsicWidth + compoundDrawablePadding + extraTolerance)
                } else {
                    event.x >= (width - paddingStart - drawable.intrinsicWidth - compoundDrawablePadding - extraTolerance)
                }
            } else false

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    isTouchingIcon = isInsideIcon
                    if (isInsideIcon) {
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        true
                    } else {
                        false
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (isTouchingIcon && isInsideIcon) {
                        isTouchingIcon = false
                        v.clearFocus()
                        val imm = v.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                        imm?.hideSoftInputFromWindow(v.windowToken, 0)
                        onIconClick()
                        true
                    } else {
                        isTouchingIcon = false
                        false
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    isTouchingIcon = false
                    false
                }
                else -> false
            }
        }
    }

    private fun mostrarDatePicker(editText: EditText, minDateFrom: EditText? = null) {
        val ctx = context ?: return
        val cal = Calendar.getInstance()
        val formato = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")).apply { isLenient = false }

        val textoAtual = editText.text.toString().trim()
        try {
            if (textoAtual.length == 10) {
                formato.parse(textoAtual)?.let { cal.time = it }
            }
        } catch (_: Exception) { }

        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)
        val day = cal.get(Calendar.DAY_OF_MONTH)

        val datePickerDialog = DatePickerDialog(ctx, { _, selectedYear, selectedMonth, selectedDay ->
            val dataFormatada = String.format(
                Locale.getDefault(),
                "%02d/%02d/%04d",
                selectedDay,
                selectedMonth + 1,
                selectedYear
            )
            editText.setText(dataFormatada)
            editText.setSelection(dataFormatada.length)
        }, year, month, day)

        if (minDateFrom != null) {
            val textoMin = minDateFrom.text.toString().trim()
            try {
                if (textoMin.length == 10) {
                    formato.parse(textoMin)?.let { minDate ->
                        datePickerDialog.datePicker.minDate = minDate.time
                    }
                }
            } catch (_: Exception) { }
        }

        datePickerDialog.show()
    }

    private fun mostrarTimePicker(editText: EditText) {
        val ctx = context ?: return
        val cal = Calendar.getInstance()
        val textoAtual = editText.text.toString().trim()

        var hour = cal.get(Calendar.HOUR_OF_DAY)
        var minute = cal.get(Calendar.MINUTE)

        if (textoAtual.length == 5 && textoAtual.contains(":")) {
            val parts = textoAtual.split(":")
            val h = parts.getOrNull(0)?.toIntOrNull()
            val m = parts.getOrNull(1)?.toIntOrNull()
            if (h != null && m != null && h in 0..23 && m in 0..59) {
                hour = h
                minute = m
            }
        }

        TimePickerDialog(ctx, { _, selectedHour, selectedMinute ->
            val horaFormatada = String.format(
                Locale.getDefault(),
                "%02d:%02d",
                selectedHour,
                selectedMinute
            )
            editText.setText(horaFormatada)
            editText.setSelection(horaFormatada.length)
        }, hour, minute, true).show()
    }

    private fun mostrarDialogoDiasEstudo(editText: EditText) {
        val ctx = context ?: return
        val textoAtual = editText.text.toString().trim()
        val checkedItems = BooleanArray(diasDaSemana.size) { index ->
            textoAtual.contains(diasDaSemana[index], ignoreCase = true)
        }

        MaterialAlertDialogBuilder(ctx)
            .setTitle("Dias de estudo")
            .setMultiChoiceItems(diasDaSemana, checkedItems) { _, which, isChecked ->
                checkedItems[which] = isChecked
            }
            .setPositiveButton("Confirmar") { _, _ ->
                val selecionados = diasDaSemana.filterIndexed { index, _ -> checkedItems[index] }
                val texto = if (selecionados.isEmpty()) {
                    "Segunda-feira"
                } else {
                    selecionados.joinToString(", ")
                }
                editText.setText(texto)
            }
            .setNeutralButton("Limpar") { _, _ ->
                editText.setText("")
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun voltar() {
        (activity as? ProjectNavigator)?.goBack() ?: parentFragmentManager.popBackStack()
    }

    private fun salvarProjeto() {
        val root = view ?: return
        val projeto = coletarDados(root)
        val ctx = context ?: return

        if (projeto == null) {
            Toast.makeText(ctx, getString(R.string.fill_project_name), Toast.LENGTH_SHORT).show()
            return
        }

        definirEstadoCarregamento(carregando = true)

        viewLifecycleOwner.lifecycleScope.launch {
            val outcome = backupRepository.createAndBackup(projeto)
            val currentContext = context ?: return@launch
            val projetoSalvo = when (outcome) {
                is CloudSyncOutcome.Synced -> {
                    Toast.makeText(
                        currentContext,
                        getString(R.string.project_saved_cloud),
                        Toast.LENGTH_SHORT
                    ).show()
                    outcome.project
                }

                is CloudSyncOutcome.NotConfigured -> {
                    Toast.makeText(
                        currentContext,
                        getString(R.string.project_saved),
                        Toast.LENGTH_SHORT
                    ).show()
                    outcome.project
                }

                is CloudSyncOutcome.Error -> {
                    Toast.makeText(
                        currentContext,
                        getString(R.string.project_saved_cloud_pending),
                        Toast.LENGTH_LONG
                    ).show()
                    outcome.project
                }
            }

            if (swAbrirCalendario.isChecked) {
                val abriu = CalendarIntentHelper.openCalendarInsert(currentContext, projetoSalvo)
                if (!abriu) {
                    Toast.makeText(
                        currentContext,
                        getString(R.string.no_calendar_app),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }

            voltar()
        }
    }

    private fun definirEstadoCarregamento(carregando: Boolean) {
        btnSalvar.isEnabled = !carregando
        btnCancelar.isEnabled = !carregando
        swAbrirCalendario.isEnabled = !carregando
        btnSalvar.text = if (carregando) {
            getString(R.string.saving_to_cloud)
        } else {
            getString(R.string.salvar)
        }
    }

    private fun setupMasks(view: View) {
        val etDataInicio = view.findViewById<EditText>(R.id.etDataInicio)
        val etDataEntrega = view.findViewById<EditText>(R.id.etDataEntrega)
        val etHorarioInicio = view.findViewById<EditText>(R.id.etHorarioInicio)
        val etHorarioTermino = view.findViewById<EditText>(R.id.etHorarioTermino)

        etDataInicio.addDateMaskWatcher()
        etDataEntrega.addDateMaskWatcher()
        etHorarioInicio.addTimeMaskWatcher()
        etHorarioTermino.addTimeMaskWatcher()
    }

    private fun coletarDados(view: View): Project? {
        val nome = view.findViewById<EditText>(R.id.etNomeProjeto).text.toString().trim()
            .take(ProjectFieldLimits.MAX_NOME)
        if (nome.isEmpty()) return null

        val disciplina = view.findViewById<EditText>(R.id.etDisciplina).text.toString().trim()
            .take(ProjectFieldLimits.MAX_DISCIPLINA)
        val dataInicio = view.findViewById<EditText>(R.id.etDataInicio).text.toString().trim()
            .take(ProjectFieldLimits.MAX_DATE)
        val dataEntrega = view.findViewById<EditText>(R.id.etDataEntrega).text.toString().trim()
            .take(ProjectFieldLimits.MAX_DATE)
        val diaEstudo = view.findViewById<EditText>(R.id.etDiaEstudo).text.toString().trim()
            .ifEmpty { "Segunda-feira" }
            .take(ProjectFieldLimits.MAX_DIA_ESTUDO)
        val horarioInicio = view.findViewById<EditText>(R.id.etHorarioInicio).text.toString().trim()
            .take(ProjectFieldLimits.MAX_TIME)
        val horarioTermino = view.findViewById<EditText>(R.id.etHorarioTermino).text.toString().trim()
            .take(ProjectFieldLimits.MAX_TIME)
        val observacoes = view.findViewById<EditText>(R.id.etObservacoes).text.toString().trim()
            .take(ProjectFieldLimits.MAX_OBSERVACOES)

        return Project(
            nome = nome,
            disciplina = disciplina,
            dataInicio = dataInicio,
            dataEntrega = dataEntrega,
            diaEstudo = diaEstudo,
            horarioInicio = horarioInicio,
            horarioTermino = horarioTermino,
            observacoes = observacoes,
            isCompleted = false
        )
    }

    private fun EditText.addDateMaskWatcher() {
        this.addTextChangedListener(object : TextWatcher {
            private var isUpdating = false
            private var oldText = ""

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                oldText = s.toString()
            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (isUpdating) return

                val clean = s.toString().filter { it.isDigit() }.take(8)
                val oldClean = oldText.filter { it.isDigit() }

                if (clean.length == oldClean.length) return

                val sb = StringBuilder()
                var index = 0
                for (i in clean.indices) {
                    if (index == 2 || index == 5) {
                        sb.append('/')
                        index++
                    }
                    sb.append(clean[i])
                    index++
                }

                isUpdating = true
                val currentFormatted = sb.toString()
                this@addDateMaskWatcher.setText(currentFormatted)
                this@addDateMaskWatcher.setSelection(currentFormatted.length)
                isUpdating = false
            }

            override fun afterTextChanged(s: Editable?) {}
        })
    }

    private fun EditText.addTimeMaskWatcher() {
        this.addTextChangedListener(object : TextWatcher {
            private var isUpdating = false
            private var oldText = ""

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                oldText = s.toString()
            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (isUpdating) return

                val clean = s.toString().filter { it.isDigit() }.take(4)
                val oldClean = oldText.filter { it.isDigit() }

                if (clean.length == oldClean.length) return

                val sb = StringBuilder()
                var index = 0
                for (i in clean.indices) {
                    if (index == 2) {
                        sb.append(':')
                        index++
                    }
                    sb.append(clean[i])
                    index++
                }

                isUpdating = true
                val currentFormatted = sb.toString()
                this@addTimeMaskWatcher.setText(currentFormatted)
                this@addTimeMaskWatcher.setSelection(currentFormatted.length)
                isUpdating = false
            }

            override fun afterTextChanged(s: Editable?) {}
        })
    }
}
