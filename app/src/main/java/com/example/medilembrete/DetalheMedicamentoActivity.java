package com.example.medilembrete;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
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
            TextView textoHorarios = findViewById(R.id.txtHorariosDetalhe);

            if (horarios == null || horarios.isEmpty()) {
                textoHorarios.setText("Nenhum horário configurado.");
                return;
            }

            StringBuilder texto = new StringBuilder("Horários: ");
            for (int indice = 0; indice < horarios.size(); indice++) {
                if (indice > 0) {
                    texto.append("  ·  ");
                }
                texto.append(horarios.get(indice).getHorario());
            }

            textoHorarios.setText(texto.toString());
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

        AppDatabase.executor.execute(() -> {
            // Remove os alarmes antes de excluir o registro que os originou.
            AgendadorNotificacoes.cancelar(this, medicamentoAtual);
            database.medicamentoDao().excluir(medicamentoAtual);
            runOnUiThread(this::finish);
        });
    }

    private void preencherDetalhes(Medicamento medicamento) {
        int corIdentificacao = obterCor(medicamento.getCorIdentificacao());
        findViewById(R.id.headerDetalhe).setBackgroundColor(corIdentificacao);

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
            return Color.rgb(255, 62, 0);
        }
    }
}