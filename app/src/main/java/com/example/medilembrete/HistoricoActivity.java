package com.example.medilembrete;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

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

/** Histórico visualmente organizado, com doses tomadas e perdidas. */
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
        findViewById(R.id.menuInicio).setOnClickListener(view ->
                NavegacaoPrincipal.irPara(this, MainActivity.class));
        findViewById(R.id.menuMedicamentos).setOnClickListener(view ->
                NavegacaoPrincipal.irPara(this, MeusMedicamentosActivity.class));
        findViewById(R.id.menuHistorico).setOnClickListener(view -> { });

        AppDatabase database = AppDatabase.getInstance(this);
        repositorio = new RegistroDoseRepository(database);
        database.medicamentoDao().listarTodos().observe(this, medicamentos -> {
            medicamentosPorId.clear();
            if (medicamentos != null) for (Medicamento m : medicamentos) medicamentosPorId.put(m.getId(), m);
            renderizarHistorico();
        });
        database.registroDoseDao().historicoCompleto().observe(this, novos -> {
            registros = novos == null ? new ArrayList<>() : novos;
            renderizarHistorico();
        });
    }

    private void renderizarHistorico() {
        listaHistorico.removeAllViews();
        int tomadas = 0, perdidas = 0;
        List<RegistroDose> concluidas = new ArrayList<>();
        for (RegistroDose registro : registros) {
            if (registro.getStatus() == StatusDose.TOMADO) {
                tomadas++;
                concluidas.add(registro);
            } else if (registro.getStatus() == StatusDose.PERDIDO) {
                perdidas++;
                concluidas.add(registro);
            }
        }

        int total = concluidas.size();
        int adesao = total == 0 ? 0 : Math.round(tomadas * 100f / total);
        TextView resumo = findViewById(R.id.txtAdesao);
        resumo.setText(adesao + "% de adesão");
        TextView detalheResumo = findViewById(R.id.txtResumoHistorico);
        detalheResumo.setText(tomadas + (tomadas == 1 ? " dose tomada" : " doses tomadas")
                + "\n" + perdidas + (perdidas == 1 ? " dose perdida" : " doses perdidas"));

        if (total == 0) {
            TextView vazio = texto(registros.isEmpty()
                    ? "Ainda não existem doses registradas."
                    : "Nenhuma dose concluída até agora. As próximas doses aparecem na tela inicial.",
                    14, Color.rgb(100, 116, 139), Typeface.NORMAL);
            vazio.setGravity(Gravity.CENTER);
            vazio.setPadding(dp(18), dp(32), dp(18), dp(32));
            listaHistorico.addView(vazio);
            return;
        }

        SimpleDateFormat data = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        SimpleDateFormat hora = new SimpleDateFormat("HH:mm", Locale.getDefault());
        for (RegistroDose registro : concluidas) listaHistorico.addView(criarCartao(registro, data, hora));
    }

    private LinearLayout criarCartao(RegistroDose registro, SimpleDateFormat formatoData, SimpleDateFormat formatoHora) {
        Medicamento medicamento = medicamentosPorId.get(registro.getMedicamentoId());
        String nome = medicamento == null ? "Medicamento removido" : medicamento.getNome();
        boolean perdido = registro.getStatus() == StatusDose.PERDIDO;
        int corStatus = perdido ? Color.rgb(180, 65, 57) : Color.rgb(48, 116, 79);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(fundo(Color.WHITE, dp(16), Color.rgb(226, 232, 240)));
        card.setElevation(dp(1));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.bottomMargin = dp(10);
        card.setLayoutParams(cp);

        LinearLayout topo = new LinearLayout(this);
        topo.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(topo, new LinearLayout.LayoutParams(-1, -2));
        TextView titulo = texto(nome, 16, Color.rgb(30, 41, 59), Typeface.BOLD);
        titulo.setMaxLines(2);
        topo.addView(titulo, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView status = texto(perdido ? "PERDIDA" : "TOMADA", 10, corStatus, Typeface.BOLD);
        status.setPadding(dp(10), dp(6), dp(10), dp(6));
        status.setBackground(fundo(perdido ? Color.rgb(253, 237, 235) : Color.rgb(232, 245, 236),
                dp(20), perdido ? Color.rgb(253, 237, 235) : Color.rgb(232, 245, 236)));
        topo.addView(status);
        long instante = registro.getDataHoraProgramada();
        TextView programada = texto("Programada para  " + formatoData.format(new Date(instante))
                + "  às  " + formatoHora.format(new Date(instante)),
                13, Color.rgb(71, 85, 105), Typeface.NORMAL);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
        pp.topMargin = dp(10);
        card.addView(programada, pp);

        if (!perdido && registro.getDataHoraRegistro() != null) {
            TextView confirmacao = texto("Confirmada às " + formatoHora.format(new Date(registro.getDataHoraRegistro())),
                    12, Color.rgb(100, 116, 139), Typeface.NORMAL);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
            rp.topMargin = dp(5);
            card.addView(confirmacao, rp);
        }
        if (medicamento != null && medicamento.getDosagem() != null && !medicamento.getDosagem().trim().isEmpty()) {
            TextView dosagem = texto(medicamento.getDosagem(), 12, Color.rgb(100, 116, 139), Typeface.NORMAL);
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(-1, -2);
            dp.topMargin = dp(5);
            card.addView(dosagem, dp);
        }
        if (perdido) {
            Button confirmar = new Button(this);
            confirmar.setText(R.string.historico_marcar_tomada);
            confirmar.setAllCaps(false);
            confirmar.setMinHeight(dp(48));
            confirmar.setTextColor(Color.rgb(30, 95, 58));
            confirmar.setBackground(fundo(Color.rgb(230, 243, 234), dp(12), Color.rgb(215, 233, 222)));
            LinearLayout.LayoutParams acao = new LinearLayout.LayoutParams(-1, -2);
            acao.topMargin = dp(12);
            card.addView(confirmar, acao);
            confirmar.setOnClickListener(v -> {
                confirmar.setEnabled(false);
                repositorio.marcarComoTomada(registro.getId(), System.currentTimeMillis(),
                        mudou -> runOnUiThread(() -> {
                            if (!mudou) {
                                confirmar.setEnabled(true);
                                Toast.makeText(this, R.string.historico_confirmacao_falhou,
                                        Toast.LENGTH_SHORT).show();
                            }
                        }));
            });
        }
        return card;
    }

    private TextView texto(String valor, int tamanho, int cor, int estilo) {
        TextView view = new TextView(this);
        view.setText(valor);
        view.setTextSize(tamanho);
        view.setTextColor(cor);
        view.setTypeface(Typeface.DEFAULT, estilo);
        return view;
    }

    private GradientDrawable fundo(int cor, int raio, int borda) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(cor);
        d.setCornerRadius(raio);
        d.setStroke(dp(1), borda);
        return d;
    }

    private int dp(int valor) {
        return (int) (valor * getResources().getDisplayMetrics().density + 0.5f);
    }
}