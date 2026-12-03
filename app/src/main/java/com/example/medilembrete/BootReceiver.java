package com.example.medilembrete;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.example.medilembrete.data.AppDatabase;

/** Reagenda os lembretes quando o Android informa que o aparelho foi iniciado. */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        NotificacaoUtils.criarCanal(context);
        PendingResult resultado = goAsync();
        AppDatabase.executor.execute(() -> {
            try {
                AgendadorNotificacoes.reagendarAgora(context);
            } finally {
                resultado.finish();
            }
        });
    }
}