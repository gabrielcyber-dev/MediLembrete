package com.example.medilembrete;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Estilo comum dos cartões de medicamentos e de doses. */
final class CartaoLista extends LinearLayout {
    CartaoLista(Context context) {
        super(context);
        setOrientation(VERTICAL);
        setPadding(dp(16), dp(14), dp(16), dp(14));

        GradientDrawable fundo = new GradientDrawable();
        fundo.setColor(Color.WHITE);
        fundo.setCornerRadius(dp(16));
        fundo.setStroke(dp(1), Color.rgb(210, 221, 238));
        setBackground(fundo);

        LayoutParams parametros = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        parametros.bottomMargin = dp(12);
        setLayoutParams(parametros);
    }

    void texto(String valor, int tamanho, int cor, boolean destaque) {
        TextView linha = new TextView(getContext());
        linha.setText(valor);
        linha.setTextColor(cor);
        linha.setTextSize(tamanho);
        if (destaque) {
            linha.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        LayoutParams parametros = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        parametros.bottomMargin = dp(4);
        addView(linha, parametros);
    }

    private int dp(int valor) {
        return Math.round(valor * getResources().getDisplayMetrics().density);
    }
}
