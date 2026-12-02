package com.example.medilembrete;

import android.app.Activity;
import android.view.View;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Mantem o conteudo dentro das areas seguras do sistema (status bar, recortes e navegacao). */
public final class InsetsUtils {
    private InsetsUtils() {}
    public static void aplicar(Activity activity) {
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);
        View raiz = activity.findViewById(android.R.id.content);
        if (raiz == null) return;
        final int esquerda = raiz.getPaddingLeft();
        final int topo = raiz.getPaddingTop();
        final int direita = raiz.getPaddingRight();
        final int baixo = raiz.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(raiz, (view, windowInsets) -> {
            Insets barras = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(esquerda + barras.left, topo + barras.top,
                    direita + barras.right, baixo + barras.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(raiz);
    }
}