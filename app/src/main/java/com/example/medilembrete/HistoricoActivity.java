package com.example.medilembrete;

import android.content.Intent;
import android.graphics.Color;
import android.widget.Button;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.medilembrete.data.AppDatabase;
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
    private RegistroDoseRepository repositorio;
    private final Map<Long, Medicamento> medicamentosPorId = new HashMap<>();
    private List<RegistroDose> registros = new ArrayList<>();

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
        repositorio = new RegistroDoseRepository(database);
        repositorio.marcarAtrasadasComoPerdidas(System.currentTimeMillis(), null);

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

        for (RegistroDose registro : registros) {
            if (registro.getStatus() == StatusDose.TOMADO) {
                tomadas++;
            } else if (registro.getStatus() == StatusDose.PERDIDO) {
                perdidas++;
            }
        }

        int total = registros.size();
        int concluidas = tomadas + perdidas;
        String adesao = concluidas == 0 ? "Sem doses concluídas"
                : Math.round(tomadas * 100f / concluidas) + "%";


        TextView resumo = findViewById(R.id.txtAdesao);
        resumo.setText(
                "Adesão ao tratamento\n"
                        + adesao + "  ·  "
                        + tomadas + " tomados  ·  "
                        + perdidas + " perdidos  ·  "
                        + (total - concluidas) + " pendentes"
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

    private CartaoLista criarItemHistorico(
            RegistroDose registro,
            SimpleDateFormat formatoData,
            SimpleDateFormat formatoHora
    ) {
        Medicamento medicamento = medicamentosPorId.get(registro.getMedicamentoId());
        CartaoLista item = new CartaoLista(this);
        int texto = Color.rgb(39, 54, 78);
        item.texto(medicamento == null ? "Medicamento" : medicamento.getNome(), 19, texto, true);

        Date programada = new Date(registro.getDataHoraProgramada());
        item.texto("Programada: " + formatoData.format(programada) + " às "
                + formatoHora.format(programada), 15, texto, false);

        StatusDose status = registro.getStatus();
        int cor = status == StatusDose.PERDIDO ? Color.rgb(166, 28, 28)
                : status == StatusDose.TOMADO ? Color.rgb(21, 96, 60) : Color.rgb(119, 76, 15);
        item.texto(obterTextoStatus(status), 15, cor, true);

        if (registro.getDataHoraRegistro() != null) {
            Date confirmada = new Date(registro.getDataHoraRegistro());
            item.texto("Confirmada: " + formatoData.format(confirmada) + " às "
                    + formatoHora.format(confirmada), 15, texto, false);
        }

        if (status == StatusDose.PERDIDO) {
            Button marcar = new Button(this);
            marcar.setText("Marcar como tomado");
            marcar.setAllCaps(false);
            marcar.setMinHeight(dp(48));
            marcar.setOnClickListener(view -> {
                marcar.setEnabled(false);
                repositorio.marcarComoTomada(registro.getId(), System.currentTimeMillis(),
                        alterou -> runOnUiThread(() -> marcar.setEnabled(!alterou)));
            });
            item.addView(marcar);
        }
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