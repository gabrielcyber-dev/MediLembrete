package com.example.medilembrete;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;

/**
 * Mantém as três abas principais como destinos independentes, sem empilhar
 * uma aba sobre a outra. A navegação inferior retorna à instância existente
 * quando o destino já está na pilha, sem recriar a tela inicial.
 */
public final class NavegacaoPrincipal {

    private NavegacaoPrincipal() {
        // Classe utilitária.
    }

    public static void irPara(Context contexto, Class<? extends Activity> destino) {
        Intent intent = new Intent(contexto, destino);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        contexto.startActivity(intent);

        if (contexto instanceof Activity) {
            ((Activity) contexto).overridePendingTransition(0, 0);
        }
    }
}
