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

import java.util.List;

/** Lista todos os medicamentos cadastrados no banco local. */
public class MeusMedicamentosActivity extends AppCompatActivity {

    private LinearLayout listaMedicamentos;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_meus_medicamentos);
        InsetsUtils.aplicar(this);

        listaMedicamentos = findViewById(R.id.listaCompletaMedicamentos);

        findViewById(R.id.menuInicio).setOnClickListener(view ->
                NavegacaoPrincipal.irPara(this, MainActivity.class));
        findViewById(R.id.menuMedicamentos).setOnClickListener(view -> {
            // A aba atual já é Medicamentos.
        });
        findViewById(R.id.menuHistorico).setOnClickListener(view ->
                NavegacaoPrincipal.irPara(this, HistoricoActivity.class));

        // A lista observa o Room e é redesenhada sempre que os dados mudam.
        AppDatabase.getInstance(this)
                .medicamentoDao()
                .listarTodos()
                .observe(this, this::mostrarMedicamentos);
    }

    private void mostrarMedicamentos(List<Medicamento> medicamentos) {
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

    private TextView criarItem(Medicamento medicamento) {
        TextView item = new TextView(this);
        item.setText(
                medicamento.getNome()
                        + "\n"
                        + medicamento.getDosagem()
                        + "  ·  "
                        + medicamento.getHorarioInicial()
        );
        item.setTextColor(Color.rgb(15, 23, 42));
        item.setTextSize(16);
        item.setPadding(dp(18), dp(18), dp(18), dp(18));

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
        parametros.bottomMargin = dp(12);
        item.setLayoutParams(parametros);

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