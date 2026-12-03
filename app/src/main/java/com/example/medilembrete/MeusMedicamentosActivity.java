package com.example.medilembrete;

import android.content.Intent;
import android.graphics.Color;
import android.util.TypedValue;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.entity.Medicamento;

import com.example.medilembrete.data.entity.Horario;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Lista todos os medicamentos cadastrados no banco local. */
public class MeusMedicamentosActivity extends AppCompatActivity {

    private LinearLayout listaMedicamentos;
    private final Map<Long, List<String>> horariosPorMedicamento = new HashMap<>();
    private List<Medicamento> medicamentos = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_meus_medicamentos);
        InsetsUtils.aplicar(this);

        listaMedicamentos = findViewById(R.id.listaCompletaMedicamentos);

        findViewById(R.id.menuInicio).setOnClickListener(view -> finish());
        findViewById(R.id.menuHistorico).setOnClickListener(view ->
                startActivity(new Intent(this, HistoricoActivity.class)));

        findViewById(R.id.btnAdicionarLista).setOnClickListener(view ->
                startActivity(new Intent(this, CadastroMedicamentoActivity.class)));

        AppDatabase database = AppDatabase.getInstance(this);
        database.medicamentoDao().listarTodos().observe(this, novosMedicamentos -> {
            medicamentos = novosMedicamentos;
            mostrarMedicamentos();
        });
        database.horarioDao().observarTodos().observe(this, horarios -> {
            horariosPorMedicamento.clear();
            for (Horario horario : horarios) {
                long id = horario.getMedicamentoId();
                List<String> horariosDoMedicamento = horariosPorMedicamento.get(id);
                if (horariosDoMedicamento == null) {
                    horariosDoMedicamento = new ArrayList<>();
                    horariosPorMedicamento.put(id, horariosDoMedicamento);
                }
                horariosDoMedicamento.add(horario.getHorario());
            }
            mostrarMedicamentos();
        });
    }

    private void mostrarMedicamentos() {
        listaMedicamentos.removeAllViews();

        int quantidade = medicamentos == null ? 0 : medicamentos.size();
        TextView contador = findViewById(R.id.txtQuantidadeLista);
        contador.setText(quantidade + " cadastrados");

        if (quantidade == 0) {
            TextView vazio = new TextView(this);
            vazio.setText("Nenhum medicamento cadastrado.");
            vazio.setTextColor(Color.GRAY);
            vazio.setPadding(dp(16), dp(32), dp(16), dp(32));
            listaMedicamentos.addView(vazio);
            return;
        }

        for (Medicamento medicamento : medicamentos) {
            listaMedicamentos.addView(criarItem(medicamento));
        }
    }

    private CartaoLista criarItem(Medicamento medicamento) {
        CartaoLista item = new CartaoLista(this);
        int texto = Color.rgb(39, 54, 78);
        item.texto(medicamento.getNome(), 19, Color.rgb(15, 23, 42), true);

        String descricao = medicamento.getForma();
        if (medicamento.getDosagem() != null && !medicamento.getDosagem().isEmpty()) {
            descricao += " · " + medicamento.getDosagem();
        }
        item.texto(descricao + " · Quantidade por dose: " + medicamento.formatarQuantidadePorDose(),
                15, texto, false);

        List<String> horarios = horariosPorMedicamento.get(medicamento.getId());
        if (horarios != null && !horarios.isEmpty()) {
            item.texto("Horários: " + TextUtils.join(" · ", horarios), 15, texto, false);
        }
        Long fim = medicamento.getDataFim();
        String duracao = fim == null ? "Uso contínuo" : "Até " + DateFormat.getDateInstance()
                .format(new Date(fim));
        if (fim != null && fim < System.currentTimeMillis()) {
            duracao = "Encerrado em " + DateFormat.getDateInstance().format(new Date(fim));
        }
        item.texto(duracao, 14, texto, false);

        TypedValue efeitoToque = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, efeitoToque, true);
        item.setForeground(getDrawable(efeitoToque.resourceId));
        item.setFocusable(true);
        item.setOnClickListener(view -> {
            Intent intent = new Intent(this, DetalheMedicamentoActivity.class);
            intent.putExtra("medicamento_id", medicamento.getId());
            startActivity(intent);
        });

        return item;
    }

    private int dp(int valor) {
        return (int) (valor * getResources().getDisplayMetrics().density + 0.5f);
    }
}