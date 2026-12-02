package com.example.medilembrete;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Tela de destaque exibida quando chega o horario de um medicamento. */
public class AlarmeActivity extends Activity {
    private long medicamentoId;
    private long instante;
    private String horario;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (android.os.Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON |
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        medicamentoId = getIntent().getLongExtra("medicamento_id", -1);
        instante = getIntent().getLongExtra("instante", System.currentTimeMillis());
        horario = getIntent().getStringExtra("horario");
        String nome = getIntent().getStringExtra("nome");
        String dosagem = getIntent().getStringExtra("dosagem");

        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setGravity(Gravity.CENTER);
        raiz.setPadding(dp(28), dp(36), dp(28), dp(36));
        raiz.setBackgroundColor(0xFF1A4FBF);

        TextView marca = texto("MEDLEMBRETE", 15, 0xFFBFDBFE);
        TextView titulo = texto("Hora do medicamento!", 27, 0xFFFFFFFF);
        TextView medicamento = texto(nome == null ? "Seu medicamento" : nome, 31, 0xFFFFFFFF);
        TextView detalhe = texto((dosagem == null ? "" : dosagem) +
                (horario == null ? "" : "\nHorário: " + horario), 18, 0xFFEAF1FF);
        raiz.addView(marca); margem(marca, 0, 0, 0, 28);
        raiz.addView(titulo); margem(titulo, 0, 0, 0, 18);
        raiz.addView(medicamento); margem(medicamento, 0, 0, 0, 12);
        raiz.addView(detalhe); margem(detalhe, 0, 0, 0, 42);

        Button tomado = botao("✓  TOMADO", 0xFF16A34A);
        tomado.setOnClickListener(v -> acao("com.example.medilembrete.TOMADO"));
        raiz.addView(tomado); margem(tomado, 0, 0, 0, 14);
        Button adiar = botao("◷  ADIAR 5 MINUTOS", 0xFFFF980F);
        adiar.setOnClickListener(v -> acao("com.example.medilembrete.ADIAR"));
        raiz.addView(adiar);
        setContentView(raiz);
        InsetsUtils.aplicar(this);
    }

    private void acao(String acao) {
        Intent i = new Intent(this, LembreteReceiver.class);
        i.setAction(acao);
        i.putExtra("medicamento_id", medicamentoId);
        i.putExtra("instante", instante);
        i.putExtra("horario", horario);
        i.putExtra("nome", getIntent().getStringExtra("nome"));
        i.putExtra("dosagem", getIntent().getStringExtra("dosagem"));
        sendBroadcast(i);
        finish();
    }

    private TextView texto(String s, int tamanho, int cor) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(tamanho); t.setTextColor(cor);
        t.setGravity(Gravity.CENTER); t.setTypeface(null, 1);
        return t;
    }
    private Button botao(String s, int cor) {
        Button b = new Button(this);
        b.setText(s); b.setTextColor(0xFFFFFFFF); b.setTextSize(15);
        b.setAllCaps(false); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(cor));
        b.setMinHeight(dp(58));
        b.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return b;
    }
    private void margem(android.view.View v, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) v.getLayoutParams();
        p.setMargins(dp(l), dp(t), dp(r), dp(b)); v.setLayoutParams(p);
    }
    private int dp(int v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
}