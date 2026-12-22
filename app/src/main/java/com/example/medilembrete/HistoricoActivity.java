package com.example.medilembrete;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.GeradorDeDoses;
import com.example.medilembrete.data.RegistroDoseRepository;
import com.example.medilembrete.data.entity.Medicamento;
import com.example.medilembrete.data.entity.RegistroDose;
import com.example.medilembrete.data.entity.StatusDose;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Apresenta o histórico de doses e um resumo dos registros armazenados. */
public class HistoricoActivity extends AppCompatActivity {

    private LinearLayout listaHistorico;
    private final Map<Long, Medicamento> medicamentosPorId = new HashMap<>();
    private List<RegistroDose> registros = new ArrayList<>();
    private RegistroDoseRepository dosesRepository;
    private long diaGerado = -1;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable atualizarPendencias = new Runnable() {
        @Override
        public void run() {
            long agora = System.currentTimeMillis();
            if (GeradorDeDoses.inicioDoDia(agora) != diaGerado) gerarAgenda(agora);
            else dosesRepository.marcarAtrasadasComoPerdidas(agora, null);
            renderizarHistorico();
            handler.postDelayed(this, 30_000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_historico);
        InsetsUtils.aplicar(this);

        listaHistorico = findViewById(R.id.listaHistorico);

        findViewById(R.id.menuInicio).setOnClickListener(view -> finish());
        findViewById(R.id.menuMedicamentos).setOnClickListener(view ->
                startActivity(new Intent(this, MeusMedicamentosActivity.class)));

        AppDatabase database = AppDatabase.getInstance(this);
        dosesRepository = new RegistroDoseRepository(database);

        // O histórico e os nomes são observados separadamente e combinados na renderização.
        database.medicamentoDao().listarTodos().observe(this, medicamentos -> {
            medicamentosPorId.clear();
            if (medicamentos != null) {
                for (Medicamento medicamento : medicamentos) {
                    medicamentosPorId.put(medicamento.getId(), medicamento);
                }
            }
            renderizarHistorico();
        });

        database.registroDoseDao().historicoCompleto().observe(this, novosRegistros -> {
            registros = novosRegistros == null ? new ArrayList<>() : novosRegistros;
            renderizarHistorico();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        gerarAgenda(System.currentTimeMillis());
        handler.removeCallbacks(atualizarPendencias);
        handler.post(atualizarPendencias);
    }

    private void gerarAgenda(long agora) {
        diaGerado = GeradorDeDoses.inicioDoDia(agora);
        // Mesmo que um alarme não seja entregue, os horários de hoje ficam disponíveis.
        dosesRepository.gerarDosesDoDia(agora, quantidade ->
                dosesRepository.marcarAtrasadasComoPerdidas(System.currentTimeMillis(), null));
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(atualizarPendencias);
        super.onPause();
    }

    private void renderizarHistorico() {
        listaHistorico.removeAllViews();

        int tomadas = 0;
        int atrasadas = 0;
        long agora = System.currentTimeMillis();

        for (RegistroDose registro : registros) {
            if (registro.getStatus() == StatusDose.TOMADO) {
                tomadas++;
            } else if (registro.getDataHoraProgramada() <= agora) {
                atrasadas++;
            }
        }

        int total = registros.size();
        int totalDecorrido = tomadas + atrasadas;
        int percentualAdesao = totalDecorrido == 0 ? 0 : Math.round(tomadas * 100f / totalDecorrido);

        TextView resumo = findViewById(R.id.txtAdesao);
        resumo.setText(
                "Adesão ao tratamento\n"
                        + percentualAdesao + "%  ·  "
                        + tomadas + " tomados  ·  "
                        + atrasadas + " sem confirmação"
        );

        if (total == 0) {
            TextView vazio = new TextView(this);
            vazio.setText("Ainda não existem doses registradas no histórico.");
            vazio.setTextColor(Color.GRAY);
            vazio.setPadding(dp(12), dp(28), dp(12), dp(28));
            listaHistorico.addView(vazio);
            return;
        }

        SimpleDateFormat formatoData =
                new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        SimpleDateFormat formatoHora =
                new SimpleDateFormat("HH:mm", Locale.getDefault());

        for (RegistroDose registro : registros) {
            listaHistorico.addView(
                    criarItemHistorico(registro, formatoData, formatoHora)
            );
        }
    }

    private View criarItemHistorico(
            RegistroDose registro,
            SimpleDateFormat formatoData,
            SimpleDateFormat formatoHora
    ) {
        Medicamento medicamento = medicamentosPorId.get(registro.getMedicamentoId());
        String nome = medicamento == null ? "Medicamento" : medicamento.getNome();

        Date dataProgramada = new Date(registro.getDataHoraProgramada());
        String quando = formatoData.format(dataProgramada)
                + " · "
                + formatoHora.format(dataProgramada);

        boolean decorrido = registro.getDataHoraProgramada() <= System.currentTimeMillis();
        boolean tomado = registro.getStatus() == StatusDose.TOMADO;
        String status = tomado ? "Tomado" : decorrido ? "Atrasado — sem confirmação" : "Pendente";

        LinearLayout item = new LinearLayout(this);
        item.setOrientation(LinearLayout.HORIZONTAL);
        item.setGravity(Gravity.CENTER_VERTICAL);
        item.setPadding(dp(16), dp(12), dp(12), dp(12));

        TextView texto = new TextView(this);
        texto.setText(nome + "\n" + quando + "\n" + status);
        texto.setTextColor(tomado ? Color.rgb(22, 135, 79)
                : decorrido ? Color.rgb(180, 83, 9) : Color.rgb(15, 23, 42));
        texto.setTextSize(14);
        item.addView(texto, new LinearLayout.LayoutParams(0, -2, 1));

        if (decorrido && !tomado) {
            Button confirmar = new Button(this);
            confirmar.setText("✓ Já tomei");
            confirmar.setAllCaps(false);
            confirmar.setMinHeight(dp(48));
            confirmar.setTextColor(Color.rgb(22, 135, 79));
            confirmar.setContentDescription("Confirmar dose de " + nome + ", " + quando);
            item.addView(confirmar, new LinearLayout.LayoutParams(-2, -2));
            confirmar.setOnClickListener(view -> new AlertDialog.Builder(this)
                    .setTitle("Confirmar registro?")
                    .setMessage("Você já tomou a dose de " + nome + " programada para " + quando
                            + "? Confirme somente se já tomou.")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Já tomei", (dialog, which) ->
                            LembreteReceiver.confirmarPeloHistorico(this, registro))
                    .show());
        }

        GradientDrawable fundo = new GradientDrawable();
        fundo.setColor(Color.WHITE);
        fundo.setCornerRadius(dp(18));
        fundo.setStroke(dp(1), Color.rgb(226, 232, 240));
        item.setBackground(fundo);

        LinearLayout.LayoutParams parametros =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
        parametros.bottomMargin = dp(10);
        item.setLayoutParams(parametros);

        return item;
    }

    private int dp(int valor) {
        return (int) (valor * getResources().getDisplayMetrics().density + 0.5f);
    }
}