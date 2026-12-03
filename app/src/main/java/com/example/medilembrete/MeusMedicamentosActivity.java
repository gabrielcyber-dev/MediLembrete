package com.example.medilembrete;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.entity.Medicamento;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Lista os medicamentos em cartões com informações práticas para consulta rápida. */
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
        findViewById(R.id.menuMedicamentos).setOnClickListener(view -> { });
        findViewById(R.id.menuHistorico).setOnClickListener(view ->
                NavegacaoPrincipal.irPara(this, HistoricoActivity.class));

        AppDatabase.getInstance(this).medicamentoDao()
                .listarTodos().observe(this, this::mostrarMedicamentos);
    }

    private void mostrarMedicamentos(List<Medicamento> medicamentos) {
        listaMedicamentos.removeAllViews();
        int quantidade = medicamentos == null ? 0 : medicamentos.size();
        ((TextView) findViewById(R.id.txtQuantidadeLista))
                .setText(quantidade + (quantidade == 1 ? " medicamento cadastrado" : " medicamentos cadastrados"));

        if (quantidade == 0) {
            TextView vazio = texto("Sua lista está vazia.\nCadastre um medicamento para organizar seus horários e lembretes.", 15,
                    Color.rgb(100, 116, 139), Typeface.NORMAL);
            vazio.setGravity(Gravity.CENTER);
            vazio.setPadding(dp(24), dp(36), dp(24), dp(36));
            listaMedicamentos.addView(vazio);
            return;
        }

        for (Medicamento medicamento : medicamentos) {
            listaMedicamentos.addView(criarCartao(medicamento));
        }
    }

    private View criarCartao(Medicamento medicamento) {
        int cor = corSegura(medicamento.getCorIdentificacao());
        LinearLayout cartao = new LinearLayout(this);
        cartao.setOrientation(LinearLayout.VERTICAL);
        cartao.setPadding(dp(0), dp(0), dp(0), dp(0));
        cartao.setBackground(fundo(Color.WHITE, dp(18), Color.rgb(226, 232, 240)));
        cartao.setElevation(dp(1));
        cartao.setClickable(true);
        cartao.setFocusable(true);

        View faixa = new View(this);
        faixa.setBackground(fundo(cor, dp(18), cor));
        LinearLayout.LayoutParams faixaParams = new LinearLayout.LayoutParams(-1, dp(5));
        cartao.addView(faixa, faixaParams);

        LinearLayout conteudo = new LinearLayout(this);
        conteudo.setOrientation(LinearLayout.VERTICAL);
        conteudo.setPadding(dp(16), dp(13), dp(16), dp(15));
        cartao.addView(conteudo, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout linhaTitulo = new LinearLayout(this);
        linhaTitulo.setGravity(Gravity.CENTER_VERTICAL);
        linhaTitulo.setOrientation(LinearLayout.HORIZONTAL);
        conteudo.addView(linhaTitulo, largura());

        TextView nome = texto(medicamento.getNome(), 18, Color.rgb(30, 41, 59), Typeface.BOLD);
        nome.setMaxLines(2);
        linhaTitulo.addView(nome, new LinearLayout.LayoutParams(0, -2, 1f));

        String situacao = situacaoTratamento(medicamento);
        boolean encerrado = "ENCERRADO".equals(situacao);
        boolean agendado = "AGENDADO".equals(situacao);
        int corSituacao = encerrado ? Color.rgb(100, 116, 139)
                : (agendado ? Color.rgb(149, 105, 36) : Color.rgb(53, 112, 82));
        int fundoSituacao = encerrado ? Color.rgb(241, 245, 249)
                : (agendado ? Color.rgb(250, 244, 226) : Color.rgb(232, 245, 236));
        TextView etiqueta = texto(situacao, 10, corSituacao, Typeface.BOLD);
        etiqueta.setPadding(dp(9), dp(5), dp(9), dp(5));
        etiqueta.setBackground(fundo(fundoSituacao, dp(20), fundoSituacao));
        linhaTitulo.addView(etiqueta);

        String dosagem = valor(medicamento.getDosagem(), "Dosagem não informada");
        String unidade = medicamento.getQuantidadePorDose() == 1
                ? unidadeSingular(medicamento.getForma()) : unidadePlural(medicamento.getForma());
        adicionarTexto(conteudo, dosagem + "  ·  " + medicamento.getQuantidadePorDose() + " " + unidade,
                14, Color.rgb(71, 85, 105), Typeface.BOLD, 7);

        adicionarDivisor(conteudo);

        adicionarLinha(conteudo, "HORÁRIOS", montarHorarios(medicamento), cor);
        adicionarLinha(conteudo, "TRATAMENTO", montarDuracao(medicamento), Color.rgb(100, 116, 139));
        adicionarLinha(conteudo, "FORMA", valor(medicamento.getForma(), "Não informada"), Color.rgb(100, 116, 139));

        String observacoes = medicamento.getObservacoes();
        if (observacoes != null && !observacoes.trim().isEmpty()) {
            adicionarTexto(conteudo, "Observação: " + observacoes.trim(), 12,
                    Color.rgb(100, 116, 139), Typeface.NORMAL, 8);
        }

        TextView acao = texto("Ver detalhes e editar  ›", 12, cor, Typeface.BOLD);
        acao.setGravity(Gravity.END);
        conteudo.addView(acao, largura());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(12);
        cartao.setLayoutParams(params);

        cartao.setOnClickListener(view -> {
            Intent intent = new Intent(this, DetalheMedicamentoActivity.class);
            intent.putExtra("medicamento_id", medicamento.getId());
            startActivity(intent);
        });
        return cartao;
    }

    private void adicionarLinha(LinearLayout pai, String rotulo, String valor, int cor) {
        LinearLayout linha = new LinearLayout(this);
        linha.setOrientation(LinearLayout.VERTICAL);
        linha.setPadding(0, dp(6), 0, dp(2));
        pai.addView(linha, largura());
        adicionarTexto(linha, rotulo, 10, Color.rgb(148, 163, 184), Typeface.BOLD, 2);
        adicionarTexto(linha, valor, 13, cor == Color.rgb(100, 116, 139)
                ? Color.rgb(51, 65, 85) : cor, Typeface.BOLD, 0);
    }

    private void adicionarDivisor(LinearLayout pai) {
        View divisor = new View(this);
        divisor.setBackgroundColor(Color.rgb(241, 245, 249));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(1));
        p.topMargin = dp(10);
        pai.addView(divisor, p);
    }

    private void adicionarTexto(LinearLayout pai, String valor, int tamanho, int cor, int estilo, int margemTopo) {
        TextView view = texto(valor, tamanho, cor, estilo);
        LinearLayout.LayoutParams p = largura();
        p.topMargin = dp(margemTopo);
        pai.addView(view, p);
    }

    private String montarHorarios(Medicamento medicamento) {
        int intervalo = medicamento.getIntervaloHoras();
        if (intervalo <= 0 || 24 % intervalo != 0) return medicamento.getHorarioInicial();
        String[] partes = medicamento.getHorarioInicial().split(":");
        try {
            int inicio = Integer.parseInt(partes[0]) * 60 + Integer.parseInt(partes[1]);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 24 / intervalo; i++) {
                if (i > 0) sb.append("   ·   ");
                int minutos = (inicio + i * intervalo * 60) % 1440;
                sb.append(String.format(Locale.getDefault(), "%02d:%02d", minutos / 60, minutos % 60));
            }
            return sb.toString();
        } catch (RuntimeException erro) {
            return medicamento.getHorarioInicial();
        }
    }

    private String situacaoTratamento(Medicamento medicamento) {
        long agora = System.currentTimeMillis();
        if (medicamento.getDataFim() != null && medicamento.getDataFim() < agora) return "ENCERRADO";
        if (medicamento.getDataInicio() > agora) return "AGENDADO";
        return "EM USO";
    }

    private String montarDuracao(Medicamento medicamento) {
        if (medicamento.getDataFim() == null) return "Uso contínuo";
        Integer dias = medicamento.getDuracaoDias();
        String periodo = dias == null ? "Tratamento com data de término" : "Por " + dias + (dias == 1 ? " dia" : " dias");
        SimpleDateFormat formato = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        return periodo + " · até " + formato.format(new Date(medicamento.getDataFim()));
    }

    private String unidadeSingular(String forma) {
        if ("Cápsula".equals(forma)) return "cápsula";
        if ("Líquido".equals(forma)) return "ml";
        if ("Comprimido".equals(forma)) return "comprimido";
        return "aplicação";
    }

    private String unidadePlural(String forma) {
        if ("Cápsula".equals(forma)) return "cápsulas";
        if ("Líquido".equals(forma)) return "ml";
        if ("Comprimido".equals(forma)) return "comprimidos";
        return "aplicações";
    }

    private String valor(String valor, String padrao) {
        return valor == null || valor.trim().isEmpty() ? padrao : valor.trim();
    }

    private int corSegura(String valor) {
        try { return Color.parseColor(valor); }
        catch (Exception erro) { return Color.rgb(198, 93, 59); }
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

    private LinearLayout.LayoutParams largura() {
        return new LinearLayout.LayoutParams(-1, -2);
    }

    private int dp(int valor) {
        return (int) (valor * getResources().getDisplayMetrics().density + 0.5f);
    }
}