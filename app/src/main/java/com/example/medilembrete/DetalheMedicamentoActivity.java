package com.example.medilembrete;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.entity.Medicamento;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Exibe os dados de um medicamento e permite editar ou excluir o registro. */
public class DetalheMedicamentoActivity extends AppCompatActivity {

    private AppDatabase database;
    private long medicamentoId;
    private Medicamento medicamentoAtual;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_detalhe_medicamento);
        InsetsUtils.aplicar(this);

        medicamentoId = getIntent().getLongExtra("medicamento_id", -1);
        database = AppDatabase.getInstance(this);

        findViewById(R.id.btnVoltarDetalhe).setOnClickListener(view -> finish());

        observarMedicamento();
        observarHorarios();

        findViewById(R.id.btnEditarDetalhe).setOnClickListener(view -> abrirEdicao());
        findViewById(R.id.btnExcluirDetalhe).setOnClickListener(view ->
                confirmarExclusao());
    }

    private void observarMedicamento() {
        database.medicamentoDao().buscarPorId(medicamentoId).observe(this, medicamento -> {
            if (medicamento == null) {
                finish();
                return;
            }

            medicamentoAtual = medicamento;
            preencherDetalhes(medicamento);
        });
    }

    private void observarHorarios() {
        database.horarioDao().listarPorMedicamento(medicamentoId).observe(this, horarios -> {
            LinearLayout listaHorarios = findViewById(R.id.layoutHorariosDetalhe);
            listaHorarios.removeAllViews();

            if (horarios == null || horarios.isEmpty()) {
                TextView vazio = new TextView(this);
                vazio.setText("Nenhum horário configurado.");
                vazio.setTextColor(Color.rgb(100, 116, 139));
                vazio.setTextSize(14);
                listaHorarios.addView(vazio);
                return;
            }

            int corDestaque = obterCor(medicamentoAtual == null
                    ? "#64748B" : medicamentoAtual.getCorIdentificacao());
            for (com.example.medilembrete.data.entity.Horario horario : horarios) {
                TextView cartaoHorario = new TextView(this);
                cartaoHorario.setText(horario.getHorario());
                cartaoHorario.setTextColor(Color.rgb(38, 52, 93));
                cartaoHorario.setTextSize(15);
                cartaoHorario.setTypeface(null, Typeface.BOLD);
                cartaoHorario.setGravity(Gravity.CENTER);
                cartaoHorario.setPadding(dp(4), dp(10), dp(4), dp(10));

                GradientDrawable fundo = new GradientDrawable();
                fundo.setColor(Color.rgb(248, 250, 252));
                fundo.setCornerRadius(dp(12));
                fundo.setStroke(dp(1), misturarComBranco(corDestaque, 0.55f));
                cartaoHorario.setBackground(fundo);

                LinearLayout.LayoutParams parametros =
                        new LinearLayout.LayoutParams(0, dp(48), 1f);
                parametros.setMargins(dp(3), 0, dp(3), 0);
                listaHorarios.addView(cartaoHorario, parametros);
            }
        });
    }

    private void abrirEdicao() {
        Intent intent = new Intent(this, CadastroMedicamentoActivity.class);
        intent.putExtra("medicamento_id", medicamentoId);
        startActivity(intent);
    }

    private void confirmarExclusao() {
        new AlertDialog.Builder(this)
                .setTitle("Excluir medicamento?")
                .setMessage("Essa ação não poderá ser desfeita.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Excluir", (dialog, which) -> excluirMedicamento())
                .show();
    }

    private void excluirMedicamento() {
        if (medicamentoAtual == null) {
            return;
        }

        Medicamento excluido = medicamentoAtual;
        AppDatabase.executor.execute(() -> {
            try {
                database.medicamentoDao().excluir(excluido);
                AgendadorNotificacoes.cancelar(this, excluido);
                runOnUiThread(this::finish);
            } catch (RuntimeException erro) {
                android.util.Log.e("DetalheMedicamento", "Falha na exclusão", erro);
                runOnUiThread(() -> android.widget.Toast.makeText(this,
                        "Não foi possível concluir a exclusão.", android.widget.Toast.LENGTH_LONG).show());
            }
        });
    }

    private void preencherDetalhes(Medicamento medicamento) {
        int corIdentificacao = obterCor(medicamento.getCorIdentificacao());
        findViewById(R.id.headerDetalhe).setBackgroundColor(
                misturarComBranco(corIdentificacao, 0.84f));

        ((TextView) findViewById(R.id.txtNomeDetalhe))
                .setText(medicamento.getNome());

        ((TextView) findViewById(R.id.txtDosagemDetalhe))
                .setText(montarResumoDosagem(medicamento));

        ((TextView) findViewById(R.id.txtFormaDetalhe))
                .setText(medicamento.getForma());

        ((TextView) findViewById(R.id.txtFrequenciaDetalhe))
                .setText(formatarFrequencia(medicamento.getIntervaloHoras()));

        ((TextView) findViewById(R.id.txtHorarioInicioDetalhe))
                .setText(medicamento.getHorarioInicial());

        ((TextView) findViewById(R.id.txtDuracaoDetalhe))
                .setText(formatarDuracao(medicamento));

        String observacoes = medicamento.getObservacoes();
        ((TextView) findViewById(R.id.txtObservacoesDetalhe))
                .setText(observacoes == null || observacoes.trim().isEmpty()
                        ? "Não há observações cadastradas."
                        : observacoes);
    }

    private String montarResumoDosagem(Medicamento medicamento) {
        String unidade = obterUnidade(medicamento);
        return medicamento.getDosagem()
                + " — "
                + medicamento.getQuantidadePorDose()
                + " "
                + unidade;
    }

    private String obterUnidade(Medicamento medicamento) {
        String forma = medicamento.getForma();
        int quantidade = medicamento.getQuantidadePorDose();

        if ("Comprimido".equals(forma)) {
            return quantidade == 1 ? "comprimido" : "comprimidos";
        }
        if ("Cápsula".equals(forma)) {
            return quantidade == 1 ? "cápsula" : "cápsulas";
        }
        if ("Líquido".equals(forma)) {
            return "ml";
        }
        return quantidade == 1 ? "aplicação" : "aplicações";
    }

    private String formatarFrequencia(int intervaloHoras) {
        return intervaloHoras == 24
                ? "1 vez ao dia"
                : intervaloHoras + " em " + intervaloHoras + " horas";
    }

    private String formatarDuracao(Medicamento medicamento) {
        if (medicamento.getDataFim() == null) {
            return "Contínuo";
        }

        Integer dias = medicamento.getDuracaoDias();
        if (dias != null) {
            return dias + " dias";
        }

        SimpleDateFormat formato =
                new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        return formato.format(new Date(medicamento.getDataFim()));
    }

    private int obterCor(String codigoCor) {
        try {
            return Color.parseColor(codigoCor);
        } catch (IllegalArgumentException erro) {
            return Color.rgb(198, 93, 59);
        }
    }

    private int misturarComBranco(int cor, float proporcaoBranco) {
        int vermelho = Math.round(Color.red(cor) * (1 - proporcaoBranco)
                + 255 * proporcaoBranco);
        int verde = Math.round(Color.green(cor) * (1 - proporcaoBranco)
                + 255 * proporcaoBranco);
        int azul = Math.round(Color.blue(cor) * (1 - proporcaoBranco)
                + 255 * proporcaoBranco);
        return Color.rgb(vermelho, verde, azul);
    }

    private int dp(int valor) {
        return (int) (valor * getResources().getDisplayMetrics().density + 0.5f);
    }
}