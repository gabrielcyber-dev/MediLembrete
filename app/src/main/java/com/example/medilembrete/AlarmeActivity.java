package com.example.medilembrete;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.core.content.ContextCompat;

/** Mostra a dose após o desbloqueio e permite fechar somente o cartão. */
public class AlarmeActivity extends ComponentActivity {

    private final BroadcastReceiver encerramento = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            String chave = getIntent().getStringExtra(NotificacaoUtils.EXTRA_CHAVE_ALERTA);
            if (chave != null && chave.equals(intent.getStringExtra(NotificacaoUtils.EXTRA_CHAVE_ALERTA))) {
                finish();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                executarAcao(LembreteReceiver.ACAO_FECHAR_CARTAO);
            }
        });
        InsetsUtils.aplicar(this);
        exibirAlerta(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        exibirAlerta(intent);
        conferirAviso();
    }

    @Override
    protected void onStart() {
        super.onStart();
        ContextCompat.registerReceiver(this, encerramento,
                new IntentFilter(NotificacaoUtils.ACAO_ALERTA_ENCERRADO),
                ContextCompat.RECEIVER_NOT_EXPORTED);
    }

    @Override
    protected void onResume() {
        super.onResume();
        conferirAviso();
    }

    @Override
    protected void onStop() {
        unregisterReceiver(encerramento);
        super.onStop();
    }

    private void conferirAviso() {
        String chave = getIntent().getStringExtra(NotificacaoUtils.EXTRA_CHAVE_ALERTA);
        if (chave != null && !NotificacaoUtils.avisoAtivo(this, chave)) {
            finish();
        }
    }

    private void exibirAlerta(Intent dados) {

        String nome = valorOuPadrao(dados.getStringExtra("nome"), "Seu medicamento");
        String forma = valorOuPadrao(dados.getStringExtra("forma"), "Medicamento");
        String dosagem = valorOuPadrao(dados.getStringExtra("dosagem"), "Consulte a orientação cadastrada");
        String quantidade = valorOuPadrao(dados.getStringExtra("quantidade"), "");
        String observacoes = valorOuPadrao(dados.getStringExtra("observacoes"), "");

        setContentView(criarConteudo(nome, forma, dosagem, quantidade, observacoes,
                dados.getStringExtra("horario")));
    }

    private View criarConteudo(
            String nome, String forma, String dosagem, String quantidade, String observacoes, String horario
    ) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.rgb(240, 244, 255));

        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setGravity(Gravity.CENTER_HORIZONTAL);
        raiz.setPadding(dp(24), dp(32), dp(24), dp(28));
        scroll.addView(raiz);

        TextView marca = texto("MEDLEMBRETE", 15, Color.rgb(26, 79, 191), Typeface.BOLD);
        marca.setLetterSpacing(0.12f);
        raiz.addView(marca, larguraConteudo());
        margem(marca, 0, 0, 0, 12);

        TextView titulo = texto("Está na hora do seu medicamento", 25,
                Color.rgb(31, 41, 70), Typeface.BOLD);
        titulo.setGravity(Gravity.CENTER);
        raiz.addView(titulo, larguraConteudo());
        margem(titulo, 0, 0, 0, 24);

        LinearLayout cartao = new LinearLayout(this);
        cartao.setOrientation(LinearLayout.VERTICAL);
        cartao.setPadding(dp(22), dp(24), dp(22), dp(24));
        cartao.setBackground(fundo(Color.WHITE, dp(22), Color.rgb(224, 231, 245)));
        cartao.setElevation(dp(3));
        raiz.addView(cartao, larguraConteudo());

        TextView rotulo = texto("MEDICAMENTO", 13, Color.rgb(91, 105, 133), Typeface.BOLD);
        cartao.addView(rotulo);
        margem(rotulo, 0, 0, 0, 7);

        TextView nomeView = texto(nome, 29, Color.rgb(26, 42, 77), Typeface.BOLD);
        cartao.addView(nomeView);
        margem(nomeView, 0, 0, 0, 18);

        adicionarInformacao(cartao, "FORMA", forma);
        adicionarInformacao(cartao, "DOSAGEM", dosagem);

        if (!quantidade.isEmpty()) {
            adicionarInformacao(cartao, "QUANTIDADE POR DOSE", quantidade);
        }
        adicionarInformacao(cartao, "HORÁRIO", valorOuPadrao(horario, "Consulte seus horários"));

        if (!observacoes.isEmpty()) {
            adicionarInformacao(cartao, "OBSERVAÇÕES", observacoes);
        }

        TextView orientacao = texto(
                "Confira as informações antes de confirmar a dose.",
                16, Color.rgb(75, 85, 110), Typeface.NORMAL
        );
        orientacao.setGravity(Gravity.CENTER);
        raiz.addView(orientacao, larguraConteudo());
        margem(orientacao, 0, 22, 0, 20);

        Button tomado = botao("✓  JÁ TOMEI", Color.rgb(22, 135, 79));
        raiz.addView(tomado, larguraConteudo());
        margem(tomado, 0, 0, 0, 12);
        tomado.setOnClickListener(view -> executarAcao(LembreteReceiver.ACAO_TOMADO));

        Button adiar = botao("◷  ADIAR POR 5 MINUTOS", Color.rgb(26, 79, 191));
        raiz.addView(adiar, larguraConteudo());
        adiar.setOnClickListener(view -> executarAcao(LembreteReceiver.ACAO_ADIAR));

        Button fechar = botao(getString(R.string.alerta_fechar_cartao), Color.rgb(71, 85, 105));
        raiz.addView(fechar, larguraConteudo());
        margem(fechar, 0, 12, 0, 0);
        fechar.setOnClickListener(view -> executarAcao(LembreteReceiver.ACAO_FECHAR_CARTAO));

        return scroll;
    }

    private void adicionarInformacao(LinearLayout cartao, String titulo, String valor) {
        TextView rotulo = texto(titulo, 12, Color.rgb(100, 116, 139), Typeface.BOLD);
        cartao.addView(rotulo);
        margem(rotulo, 0, 0, 0, 3);

        TextView conteudo = texto(valor, 20, Color.rgb(31, 41, 70), Typeface.NORMAL);
        cartao.addView(conteudo);
        margem(conteudo, 0, 0, 0, 14);
    }

    private void executarAcao(String acao) {
        Intent intent = new Intent(this, LembreteReceiver.class);
        intent.putExtras(getIntent());
        intent.setAction(acao);
        sendBroadcast(intent);
        finish();
    }

    private TextView texto(String valor, int tamanhoSp, int cor, int estilo) {
        TextView view = new TextView(this);
        view.setText(valor);
        view.setTextSize(tamanhoSp);
        view.setTextColor(cor);
        view.setTypeface(Typeface.DEFAULT, estilo);
        view.setIncludeFontPadding(true);
        return view;
    }

    private Button botao(String titulo, int cor) {
        Button button = new Button(this);
        button.setText(titulo);
        button.setTextSize(17);
        button.setTextColor(Color.WHITE);
        button.setAllCaps(false);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setMinHeight(dp(64));
        button.setBackground(fundo(cor, dp(16), cor));
        button.setElevation(dp(2));
        return button;
    }

    private GradientDrawable fundo(int cor, int raio, int borda) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(cor);
        drawable.setCornerRadius(raio);
        drawable.setStroke(dp(1), borda);
        return drawable;
    }

    private LinearLayout.LayoutParams larguraConteudo() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
    }

    private void margem(View view, int esquerda, int topo, int direita, int baixo) {
        LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) view.getLayoutParams();
        params.setMargins(dp(esquerda), dp(topo), dp(direita), dp(baixo));
        view.setLayoutParams(params);
    }

    private String valorOuPadrao(String valor, String padrao) {
        return valor == null || valor.trim().isEmpty() ? padrao : valor;
    }

    private int dp(int valor) {
        return (int) (valor * getResources().getDisplayMetrics().density + 0.5f);
    }
}