package com.example.medilembrete;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Reagenda os lembretes quando o Android informa que o aparelho foi iniciado. */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            return;
        }

        NotificacaoUtils.criarCanal(context);
        PendingResult resultado = goAsync();
        Context app = context.getApplicationContext();
        com.example.medilembrete.data.AppDatabase.executor.execute(() -> {
            try { AgendadorNotificacoes.reagendarTodosSync(app); }
            finally { resultado.finish(); }
        });
    }
}