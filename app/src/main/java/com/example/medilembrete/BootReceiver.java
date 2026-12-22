package com.example.medilembrete;

import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

/** Restaura alarmes após reinício, atualização e concessão de acesso a alarmes exatos. */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        String acao = intent.getAction();
        if (AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED.equals(acao)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                AlarmManager manager = context.getSystemService(AlarmManager.class);
                if (manager == null || !manager.canScheduleExactAlarms()) return;
            }
        } else if (!Intent.ACTION_BOOT_COMPLETED.equals(acao)
                && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(acao)) {
            return;
        }

        Context app = context.getApplicationContext();
        PendingResult resultado = goAsync();
        AgendadorNotificacoes.executor.execute(() -> {
            try {
                NotificacaoUtils.criarCanal(app);
                AgendadorNotificacoes.reagendarTodosSync(app);
            } catch (RuntimeException erro) {
                Log.e("BootReceiver", "Falha ao restaurar lembretes", erro);
            } finally {
                resultado.finish();
            }
        });
    }
}
