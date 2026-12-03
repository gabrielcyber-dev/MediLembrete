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
        // Classe utilitária: não deve ser instanciada.
    }

    public static void aplicar(Activity activity) {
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
            Insets barrasSistema = insetsJanela.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout()
            );

            view.setPadding(
                    paddingEsquerdo + barrasSistema.left,
                    paddingSuperior + barrasSistema.top,
                    paddingDireito + barrasSistema.right,
                    paddingInferior + barrasSistema.bottom
            );

            // Os espaços seguros já foram aplicados à raiz; não os aplique novamente nos filhos.
            return WindowInsetsCompat.CONSUMED;
        });

        ViewCompat.requestApplyInsets(raiz);
    }
}