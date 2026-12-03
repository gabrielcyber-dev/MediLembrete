package com.example.medilembrete;

import android.app.Activity;
import android.app.KeyguardManager;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Tela de detalhes do lembrete, aberta quando a pessoa toca no aviso flutuante.
 * A interface prioriza textos grandes, contraste alto e ações fáceis de tocar.
 */
public class AlarmeActivity extends Activity {

    static final String ACAO_CARTAO = "com.example.medilembrete.CARTAO_ALARME";

    private GestureDetector gestosDoCartao;
    private long medicamentoId;
    private long instanteProgramado;
    private String horario;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        mostrar(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        mostrar(intent);
    }

    private void mostrar(Intent dados) {
        boolean cartao = ACAO_CARTAO.equals(dados.getAction());
        prepararJanela(cartao);
        medicamentoId = dados.getLongExtra("medicamento_id", -1);
        instanteProgramado = dados.getLongExtra("instante", System.currentTimeMillis());
        horario = dados.getStringExtra("horario");

        gestosDoCartao = null;
        if (cartao) {
            mostrarCartao();
            return;
        }

        String nome = valorOuPadrao(dados.getStringExtra("nome"), "Seu medicamento");
        String forma = valorOuPadrao(dados.getStringExtra("forma"), "Medicamento");
        String dosagem = valorOuPadrao(dados.getStringExtra("dosagem"), "Consulte a orientação cadastrada");
        String quantidade = valorOuPadrao(dados.getStringExtra("quantidade"), "");
        String observacoes = valorOuPadrao(dados.getStringExtra("observacoes"), "");

        setContentView(criarConteudo(nome, forma, dosagem, quantidade, observacoes));
        InsetsUtils.aplicar(this);
    }

    private void prepararJanela(boolean cartao) {
        Window window = getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(cartao);
            setTurnScreenOn(cartao);
        } else if (cartao) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }

        window.setStatusBarColor(Color.rgb(20, 57, 139));
        window.setNavigationBarColor(Color.rgb(20, 57, 139));
    }

    private void mostrarCartao() {
        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setPadding(dp(24), dp(24), dp(24), dp(24));
        raiz.setBackgroundColor(Color.rgb(240, 244, 255));
        raiz.addView(texto("Hora do medicamento", 26, Color.rgb(31, 41, 70), Typeface.BOLD));
        raiz.addView(texto("Deslize para o lado para silenciar o toque ou para cima para ocultar.",
                16, Color.rgb(75, 85, 110), Typeface.NORMAL));

        Button abrir = botao("Abrir lembrete", Color.rgb(26, 79, 191));
        raiz.addView(abrir);
        abrir.setOnClickListener(view -> abrirDetalhes());

        Button silenciar = new Button(this);
        silenciar.setText("Silenciar toque");
        raiz.addView(silenciar);
        silenciar.setOnClickListener(view -> silenciarCartao());

        Button ocultar = new Button(this);
        ocultar.setText("Ocultar");
        raiz.addView(ocultar);
        ocultar.setOnClickListener(view -> finish());

        gestosDoCartao = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent evento) {
                return true;
            }

            @Override
            public boolean onFling(MotionEvent inicio, MotionEvent fim, float vx, float vy) {
                if (inicio == null) {
                    return false;
                }
                float dx = fim.getX() - inicio.getX();
                float dy = fim.getY() - inicio.getY();
                if (Math.abs(dx) > Math.abs(dy) && Math.abs(dx) > dp(64)) {
                    silenciarCartao();
                    return true;
                }
                if (-dy > dp(64) && Math.abs(dy) > Math.abs(dx)) {
                    finish();
                    return true;
                }
                return false;
            }
        });
        ScrollView conteudo = new ScrollView(this);
        conteudo.addView(raiz);
        setContentView(conteudo);
        InsetsUtils.aplicar(this);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent evento) {
        if (gestosDoCartao != null && gestosDoCartao.onTouchEvent(evento)
                && evento.getActionMasked() == MotionEvent.ACTION_UP) {
            return true;
        }
        return super.dispatchTouchEvent(evento);
    }

    private void silenciarCartao() {
        AlarmeService.silenciar(LembreteReceiver.gerarIdNotificacao(medicamentoId, horario));
        finish();
    }

    private void abrirDetalhes() {
        KeyguardManager bloqueio = getSystemService(KeyguardManager.class);
        Intent detalhes = new Intent(getIntent()).setAction(null);
        if (!bloqueio.isKeyguardLocked()) {
            setIntent(detalhes);
            mostrar(detalhes);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            bloqueio.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
                @Override
                public void onDismissSucceeded() {
                    setIntent(detalhes);
                    mostrar(detalhes);
                }
            });
        } else {
            startActivity(detalhes);
            finish();
        }
    }

    private View criarConteudo(
            String nome, String forma, String dosagem, String quantidade, String observacoes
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
        intent.putExtra("medicamento_id", medicamentoId);
        intent.putExtra("instante", instanteProgramado);
        intent.putExtra("horario", horario);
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