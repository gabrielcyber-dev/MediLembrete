package com.example.medilembrete;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import androidx.core.app.NotificationManagerCompat;
import android.os.Build;

/** Centraliza a configuração do canal usado pelos avisos de medicamentos. */
public final class NotificacaoUtils {

    // Um ID novo permite aplicar as configurações atualizadas sem herdar o canal anterior.
    public static final String CHANNEL_ID = "medicamentos_popup_v5";

    private NotificacaoUtils() {
        // Classe utilitária: não deve ser instanciada.
    }

    public static void criarCanal(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }

        NotificationChannel canal = new NotificationChannel(
                CHANNEL_ID,
                "Lembretes de medicamentos",
                NotificationManager.IMPORTANCE_HIGH
        );
        canal.setDescription("Avisos importantes dos horários de medicamentos");

        // O serviço controla o som e a vibração de forma independente.
        canal.enableVibration(false);
        canal.setSound(null, null);

        NotificationManager gerenciador =
                context.getSystemService(NotificationManager.class);
        if (gerenciador != null) {
            gerenciador.createNotificationChannel(canal);
        }
    }

    static boolean lembretesHabilitados(Context context) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return false;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return true;
        }
        NotificationChannel canal = context.getSystemService(NotificationManager.class)
                .getNotificationChannel(CHANNEL_ID);
        return canal != null && canal.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }
}
