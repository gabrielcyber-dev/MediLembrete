package com.example.medilembrete;

import android.app.Activity;
import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * Aplica os espaços seguros do Android para que o conteúdo não fique atrás
 * da barra de status, dos recortes de tela ou da navegação por gestos/botões.
 */
public final class InsetsUtils {

    private InsetsUtils() {
    }

    public static void aplicar(Activity activity) {
        aplicar(activity, false);
    }

    public static void aplicar(Activity activity, boolean incluirTeclado) {
        WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);

        View raiz = activity.findViewById(android.R.id.content);
        if (raiz == null) {
            return;
        }

        // Guarda o padding original para somar os insets sem acumular valores.
        int paddingEsquerdo = raiz.getPaddingLeft();
        int paddingSuperior = raiz.getPaddingTop();
        int paddingDireito = raiz.getPaddingRight();
        int paddingInferior = raiz.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(raiz, (view, insetsJanela) -> {
            int tipos = WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout();
            if (incluirTeclado) {
                // A união pega o maior inset inferior, sem somar teclado e navegação.
                tipos |= WindowInsetsCompat.Type.ime();
            }
            Insets espacoSeguro = insetsJanela.getInsets(tipos);

            view.setPadding(
                    paddingEsquerdo + espacoSeguro.left,
                    paddingSuperior + espacoSeguro.top,
                    paddingDireito + espacoSeguro.right,
                    paddingInferior + espacoSeguro.bottom
            );

            // Os espaços seguros já foram aplicados à raiz; não os aplique novamente nos filhos.
            return WindowInsetsCompat.CONSUMED;
        });

        ViewCompat.requestApplyInsets(raiz);
    }
}