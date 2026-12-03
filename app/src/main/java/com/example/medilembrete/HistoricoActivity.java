package com.example.medilembrete;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.medilembrete.data.AppDatabase;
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_historico);
        InsetsUtils.aplicar(this);

        listaHistorico = findViewById(R.id.listaHistorico);

        findViewById(R.id.menuInicio).setOnClickListener(view ->
                NavegacaoPrincipal.irPara(this, MainActivity.class));
        findViewById(R.id.menuMedicamentos).setOnClickListener(view ->
                NavegacaoPrincipal.irPara(this, MeusMedicamentosActivity.class));
        findViewById(R.id.menuHistorico).setOnClickListener(view -> {
            // A aba atual já é Histórico.
        });

        AppDatabase database = AppDatabase.getInstance(this);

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

    private void renderizarHistorico() {
        listaHistorico.removeAllViews();

        int tomadas = 0;
        int perdidas = 0;
        List<RegistroDose> dosesConcluidas = new ArrayList<>();

        for (RegistroDose registro : registros) {
            if (registro.getStatus() == StatusDose.TOMADO) {
                tomadas++;
                dosesConcluidas.add(registro);
            } else if (registro.getStatus() == StatusDose.PERDIDO) {
                perdidas++;
                dosesConcluidas.add(registro);
            }
        }

        // Doses futuras continuam na agenda da tela inicial; não são histórico.
        int total = dosesConcluidas.size();
        int percentualAdesao = total == 0 ? 0 : Math.round(tomadas * 100f / total);

        TextView resumo = findViewById(R.id.txtAdesao);
        resumo.setText(
                "Adesão ao tratamento\n"
                        + percentualAdesao + "%  ·  "
                        + tomadas + " tomados  ·  "
                        + perdidas + " perdidos"
        );

        if (total == 0) {
            TextView vazio = new TextView(this);
            vazio.setText(registros.isEmpty()
                    ? "Ainda não existem doses registradas."
                    : "Nenhuma dose concluída até agora. As próximas doses aparecem na tela inicial.");
            vazio.setTextColor(Color.GRAY);
            vazio.setPadding(dp(12), dp(28), dp(12), dp(28));
            listaHistorico.addView(vazio);
            return;
        }

        SimpleDateFormat formatoData =
                new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        SimpleDateFormat formatoHora =
                new SimpleDateFormat("HH:mm", Locale.getDefault());

        for (RegistroDose registro : dosesConcluidas) {
            listaHistorico.addView(
                    criarItemHistorico(registro, formatoData, formatoHora)
            );
        }
    }

    private TextView criarItemHistorico(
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

        String status = obterTextoStatus(registro.getStatus());

        TextView item = new TextView(this);
        item.setText(nome + "\n" + quando + "     " + status);
        item.setTextColor(registro.getStatus() == StatusDose.PERDIDO
                ? Color.rgb(220, 38, 38)
                : Color.rgb(15, 23, 42));
        item.setTextSize(14);
        item.setPadding(dp(16), dp(16), dp(16), dp(16));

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

    private String obterTextoStatus(StatusDose status) {
        if (status == StatusDose.TOMADO) {
            return "Tomado";
        }
        if (status == StatusDose.PERDIDO) {
            return "Perdido";
        }
        return "Pendente";
    }

    private int dp(int valor) {
        return (int) (valor * getResources().getDisplayMetrics().density + 0.5f);
    }
}