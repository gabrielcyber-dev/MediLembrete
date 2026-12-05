package com.example.medilembrete;

import android.app.TimePickerDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.GeradorDeDoses;
import com.example.medilembrete.data.MedicamentoRepository;
import com.example.medilembrete.data.RegistroDoseRepository;
import com.example.medilembrete.data.entity.Medicamento;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Formulário único para cadastrar e editar medicamentos.
 * A presença do ID recebido pela Intent define qual operação será executada.
 */
public class CadastroMedicamentoActivity extends AppCompatActivity {

    private static final String EXTRA_MEDICAMENTO_ID = "medicamento_id";
    private static final long ID_INVALIDO = -1L;

    private static final String[] CORES = {
            "#C65D3B", "#7656A6", "#3D8F91", "#56865C", "#B8792F"
    };

    private EditText etNome;
    private EditText etDosagem;
    private EditText etQuantidade;
    private EditText etDuracaoDias;
    private EditText etObservacoes;
    private TextView tvHorarioInicial;
    private TextView tvUnidadeQuantidade;
    private TextView tvTitulo;
    private TextView tvAvisoInjecao;
    private LinearLayout layoutPreviaHorarios;
    private RadioGroup rgForma;
    private RadioGroup rgFrequencia;
    private RadioGroup rgCor;
    private CheckBox cbContinuo;
    private Button btnSalvar;

    private MedicamentoRepository repository;

    private long medicamentoId = ID_INVALIDO;
    private long dataInicioOriginal;
    private Medicamento medicamentoOriginal;
    private String horarioInicial = "08:00";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cadastro_medicamento);
        InsetsUtils.aplicar(this, true);
        ScrollView formulario = findViewById(R.id.scrollFormulario);
        formulario.addOnLayoutChangeListener((view, left, top, right, bottom,
                                               oldLeft, oldTop, oldRight, oldBottom) -> {
            if (bottom - top >= oldBottom - oldTop) {
                return;
            }
            if (formulario.findFocus() instanceof EditText) {
                EditText campo = (EditText) formulario.findFocus();
                campo.requestRectangleOnScreen(new Rect(0, 0, campo.getWidth(), campo.getHeight()));
            }
        });

        inicializarDependencias();
        vincularComponentes();
        configurarEventos();

        medicamentoId = getIntent().getLongExtra(EXTRA_MEDICAMENTO_ID, ID_INVALIDO);
        atualizarModoDaTela();

        if (estaEditando()) {
            btnSalvar.setEnabled(false);
            carregarMedicamentoExistente();
        } else {
            dataInicioOriginal = System.currentTimeMillis();
            atualizarUnidade();
            atualizarPreviaHorarios();
        }
    }

    private void inicializarDependencias() {
        repository = new MedicamentoRepository(AppDatabase.getInstance(this));
    }

    private void vincularComponentes() {
        etNome = findViewById(R.id.etNome);
        etDosagem = findViewById(R.id.etDosagem);
        etQuantidade = findViewById(R.id.etQuantidade);
        etDuracaoDias = findViewById(R.id.etDuracaoDias);
        etObservacoes = findViewById(R.id.etObservacoes);

        tvHorarioInicial = findViewById(R.id.tvHorarioInicial);
        tvUnidadeQuantidade = findViewById(R.id.tvUnidadeQuantidade);
        tvTitulo = findViewById(R.id.txtTituloCadastro);
        tvAvisoInjecao = findViewById(R.id.tvAvisoInjecao);

        layoutPreviaHorarios = findViewById(R.id.tvPreviaHorarios);
        rgForma = findViewById(R.id.rgForma);
        rgFrequencia = findViewById(R.id.rgFrequencia);
        rgCor = findViewById(R.id.rgCor);
        cbContinuo = findViewById(R.id.cbContinuo);
        btnSalvar = findViewById(R.id.btnSalvar);
    }

    private void configurarEventos() {
        tvHorarioInicial.setOnClickListener(view -> abrirSeletorHorario());

        rgForma.setOnCheckedChangeListener((group, checkedId) -> atualizarUnidade());
        rgFrequencia.setOnCheckedChangeListener((group, checkedId) -> atualizarPreviaHorarios());

        cbContinuo.setOnCheckedChangeListener((button, marcado) -> {
            etDuracaoDias.setEnabled(!marcado);
            if (marcado) {
                etDuracaoDias.setText("");
            }
        });

        btnSalvar.setOnClickListener(view -> salvar());
        findViewById(R.id.btnVoltar).setOnClickListener(view -> finish());
    }

    private void atualizarModoDaTela() {
        if (estaEditando()) {
            tvTitulo.setText("Editar medicamento");
            btnSalvar.setText("Salvar alterações");
        } else {
            tvTitulo.setText("Novo medicamento");
            btnSalvar.setText("✓  Salvar medicamento");
        }
    }

    private boolean estaEditando() {
        return medicamentoId != ID_INVALIDO;
    }

    /**
     * Recupera o registro e seus horários pelo mesmo ID enviado pela tela de detalhes.
     * Assim, o formulário é preenchido com os dados existentes em vez de iniciar um cadastro.
     */
    private void carregarMedicamentoExistente() {
        AppDatabase db = AppDatabase.getInstance(this);

        db.medicamentoDao().buscarPorId(medicamentoId).observe(this, medicamento -> {
            if (medicamento == null) {
                Toast.makeText(this, "Medicamento não encontrado.", Toast.LENGTH_LONG).show();
                finish();
                return;
            }
            preencherFormulario(medicamento);
        });


    }

    private void preencherFormulario(Medicamento medicamento) {
        medicamentoOriginal = medicamento;

        etNome.setText(medicamento.getNome());
        etDosagem.setText(medicamento.getDosagem());
        etQuantidade.setText(String.valueOf(medicamento.getQuantidadePorDose()));
        etObservacoes.setText(medicamento.getObservacoes());
        horarioInicial = medicamento.getHorarioInicial();
        tvHorarioInicial.setText(horarioInicial);
        dataInicioOriginal = medicamento.getDataInicio();

        selecionarForma(medicamento.getForma());
        selecionarCor(medicamento.getCorIdentificacao());
        selecionarFrequencia(medicamento.getIntervaloHoras());

        boolean tratamentoContinuo = medicamento.getDataFim() == null;
        cbContinuo.setChecked(tratamentoContinuo);
        etDuracaoDias.setEnabled(!tratamentoContinuo);
        etDuracaoDias.setText(medicamento.getDuracaoDias() == null
                ? "" : String.valueOf(medicamento.getDuracaoDias()));

        atualizarUnidade();
        atualizarPreviaHorarios();
        btnSalvar.setEnabled(true);
    }

    private void selecionarForma(String forma) {
        if ("Cápsula".equals(forma)) {
            rgForma.check(R.id.formaCapsula);
        } else if ("Líquido".equals(forma)) {
            rgForma.check(R.id.formaLiquido);
        } else if ("Loção".equals(forma)) {
            rgForma.check(R.id.formaLocao);
        } else if ("Spray".equals(forma)) {
            rgForma.check(R.id.formaSpray);
        } else if ("Injeção".equals(forma)) {
            rgForma.check(R.id.formaInjecao);
        } else {
            rgForma.check(R.id.formaComprimido);
        }
    }

    private void selecionarCor(String cor) {
        if (CORES[1].equalsIgnoreCase(cor) || "#7902E8".equalsIgnoreCase(cor)) {
            rgCor.check(R.id.corRoxo);
        } else if (CORES[2].equalsIgnoreCase(cor) || "#10F0FF".equalsIgnoreCase(cor)) {
            rgCor.check(R.id.corCiano);
        } else if (CORES[3].equalsIgnoreCase(cor) || "#8EEB10".equalsIgnoreCase(cor)) {
            rgCor.check(R.id.corVerde);
        } else if (CORES[4].equalsIgnoreCase(cor) || "#FF980F".equalsIgnoreCase(cor)) {
            rgCor.check(R.id.corLaranjaClaro);
        } else {
            rgCor.check(R.id.corLaranja);
        }
    }

    private void selecionarFrequencia(int intervaloHoras) {
        if (intervaloHoras == 6) {
            rgFrequencia.check(R.id.freq6);
        } else if (intervaloHoras == 8) {
            rgFrequencia.check(R.id.freq8);
        } else if (intervaloHoras == 12) {
            rgFrequencia.check(R.id.freq12);
        } else {
            rgFrequencia.check(R.id.freq24);
        }
    }

    private void abrirSeletorHorario() {
        Calendar agora = Calendar.getInstance();
        new TimePickerDialog(this, (view, hora, minuto) -> {
            horarioInicial = String.format(Locale.getDefault(), "%02d:%02d", hora, minuto);
            tvHorarioInicial.setText(horarioInicial);
            atualizarPreviaHorarios();
        }, agora.get(Calendar.HOUR_OF_DAY), agora.get(Calendar.MINUTE), true).show();
    }

    private int intervaloSelecionado() {
        int idSelecionado = rgFrequencia.getCheckedRadioButtonId();

        if (idSelecionado == R.id.freq6) return 6;
        if (idSelecionado == R.id.freq8) return 8;
        if (idSelecionado == R.id.freq12) return 12;
        return 24;
    }

    private String formaSelecionada() {
        int idSelecionado = rgForma.getCheckedRadioButtonId();

        if (idSelecionado == R.id.formaCapsula) return "Cápsula";
        if (idSelecionado == R.id.formaLiquido) return "Líquido";
        if (idSelecionado == R.id.formaLocao) return "Loção";
        if (idSelecionado == R.id.formaSpray) return "Spray";
        if (idSelecionado == R.id.formaInjecao) return "Injeção";
        return "Comprimido";
    }

    private String unidadeSelecionada() {
        String forma = formaSelecionada();

        if ("Comprimido".equals(forma)) return "comprimidos";
        if ("Cápsula".equals(forma)) return "cápsulas";
        if ("Líquido".equals(forma)) return "ml";
        return "aplicações";
    }

    private void atualizarUnidade() {
        if (tvUnidadeQuantidade != null) {
            tvUnidadeQuantidade.setText(
                    "Quantidade por dose (" + unidadeSelecionada() + ") *"
            );
            tvAvisoInjecao.setVisibility("Injeção".equals(formaSelecionada())
                    ? android.view.View.VISIBLE : android.view.View.GONE);
        }
    }

    private String corSelecionada() {
        int idSelecionado = rgCor.getCheckedRadioButtonId();

        if (idSelecionado == R.id.corRoxo) return CORES[1];
        if (idSelecionado == R.id.corCiano) return CORES[2];
        if (idSelecionado == R.id.corVerde) return CORES[3];
        if (idSelecionado == R.id.corLaranjaClaro) return CORES[4];
        return CORES[0];
    }

    /**
     * Calcula os horários em ciclos de 24 horas a partir do horário inicial.
     * A prévia e os horários persistidos usam exatamente a mesma regra.
     */
    private List<String> calcularHorarios() {
        return GeradorDeDoses.horariosDoCiclo(horarioInicial, intervaloSelecionado());
    }

    private void atualizarPreviaHorarios() {
        if (layoutPreviaHorarios == null || rgFrequencia == null) {
            return;
        }

        layoutPreviaHorarios.removeAllViews();

        for (String horario : calcularHorarios()) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setGravity(Gravity.CENTER);
            card.setPadding(dp(8), dp(10), dp(8), dp(10));

            GradientDrawable fundo = new GradientDrawable();
            fundo.setColor(Color.WHITE);
            fundo.setCornerRadius(dp(12));
            fundo.setStroke(dp(1), Color.rgb(219, 229, 246));
            card.setBackground(fundo);

            LinearLayout.LayoutParams parametros =
                    new LinearLayout.LayoutParams(0, dp(58), 1f);
            parametros.setMargins(dp(3), 0, dp(3), 0);
            layoutPreviaHorarios.addView(card, parametros);

            TextView textoHorario = new TextView(this);
            textoHorario.setText(horario);
            textoHorario.setTextColor(Color.rgb(26, 79, 191));
            textoHorario.setTextSize(15);
            textoHorario.setTypeface(null, Typeface.BOLD);
            card.addView(textoHorario);
        }
    }

    private void salvar() {
        String nome = etNome.getText().toString().trim();
        String dosagem = etDosagem.getText().toString().trim();
        String quantidadeTexto = etQuantidade.getText().toString().trim();
        String duracaoTexto = etDuracaoDias.getText().toString().trim();

        if (nome.isEmpty()) {
            etNome.setError("Informe o nome");
            return;
        }
        if (dosagem.isEmpty()) {
            etDosagem.setError("Informe a dosagem");
            return;
        }

        int quantidade;
        try {
            quantidade = Integer.parseInt(quantidadeTexto);
            if (quantidade <= 0) throw new NumberFormatException();
        } catch (NumberFormatException erro) {
            etQuantidade.setError("Informe uma quantidade maior que zero");
            return;
        }

        Integer duracaoDias = null;
        Long dataFim = null;
        if (!cbContinuo.isChecked()) {
            try {
                duracaoDias = Integer.parseInt(duracaoTexto);
                if (duracaoDias <= 0) throw new NumberFormatException();
            } catch (NumberFormatException erro) {
                etDuracaoDias.setError("Informe a duração em dias ou marque contínua");
                return;
            }
            dataFim = GeradorDeDoses.fimPorDuracao(dataInicioOriginal, duracaoDias);
        }

        String observacoes = etObservacoes.getText().toString().trim();
        Medicamento medicamento = new Medicamento(
                nome,
                dosagem,
                quantidade,
                dataInicioOriginal,
                dataFim,
                observacoes.isEmpty() ? null : observacoes,
                formaSelecionada(),
                corSelecionada(),
                horarioInicial,
                intervaloSelecionado(),
                duracaoDias
        );

        if (estaEditando()) {
            medicamento.setId(medicamentoId);
        }

        btnSalvar.setEnabled(false);
        Medicamento anterior = medicamentoOriginal;

        try {
            List<String> horarios = calcularHorarios();
            MedicamentoRepository.Callback callback = new MedicamentoRepository.Callback() {
                @Override
                public void aoConcluir(long idSalvo) {
                    int mensagem;
                    try {
                        if (estaEditando()) {
                            AgendadorNotificacoes.cancelar(CadastroMedicamentoActivity.this, anterior);
                        }
                        AgendadorNotificacoes.reagendarMedicamentoSync(
                                CadastroMedicamentoActivity.this, idSalvo);
                        mensagem = mensagemDeMedicamentoSalvo();
                    } catch (RuntimeException erro) {
                        android.util.Log.e("CadastroMedicamento", "Falha ao agendar medicamento salvo", erro);
                        mensagem = R.string.medicamento_salvo_sem_alarme;
                    }

                    long agora = System.currentTimeMillis();
                    RegistroDoseRepository doses =
                            new RegistroDoseRepository(AppDatabase.getInstance(CadastroMedicamentoActivity.this));
                    doses.gerarDosesDoDia(agora, null);
                    doses.gerarDosesDoDia(GeradorDeDoses.inicioDoDiaSeguinte(agora), null);
                    int mensagemFinal = mensagem;
                    runOnUiThread(() -> {
                        Toast.makeText(CadastroMedicamentoActivity.this,
                                mensagemFinal,
                                Toast.LENGTH_LONG).show();
                        setResult(RESULT_OK);
                        finish();
                    });
                }

                @Override
                public void aoFalhar(RuntimeException erro) {
                    runOnUiThread(() -> {
                        btnSalvar.setEnabled(true);
                        Toast.makeText(CadastroMedicamentoActivity.this,
                                "Não foi possível salvar o medicamento.", Toast.LENGTH_LONG).show();
                    });
                }
            };

            if (estaEditando()) {
                repository.atualizar(medicamento, horarios, callback);
            } else {
                repository.cadastrar(medicamento, horarios, callback);
            }
        } catch (IllegalArgumentException erro) {
            btnSalvar.setEnabled(true);
            Toast.makeText(this, erro.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private int mensagemDeMedicamentoSalvo() {
        if (!NotificacaoUtils.notificacoesPermitidas(this)) {
            return R.string.medicamento_salvo_sem_notificacoes;
        }
        if (!AgendadorNotificacoes.podeAgendarExato(this)) {
            return R.string.medicamento_salvo_alarme_aproximado;
        }
        return estaEditando() ? R.string.medicamento_atualizado : R.string.medicamento_salvo;
    }

    private int dp(int valor) {
        return (int) (valor * getResources().getDisplayMetrics().density + 0.5f);
    }
}