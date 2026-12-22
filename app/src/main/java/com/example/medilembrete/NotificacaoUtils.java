package com.example.medilembrete;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

/** Centraliza a configuração do canal usado pelos avisos de medicamentos. */
public final class NotificacaoUtils {

    // Um ID novo permite aplicar as configurações atualizadas sem herdar o canal anterior.
    public static final String CHANNEL_ID = "medicamentos_popup_v4";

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

        // O próprio canal entrega a vibração, sem depender de uma Activity ou do processo.
        canal.enableVibration(true);
        canal.setVibrationPattern(new long[]{0, 900, 450, 900, 450});

        // Prioriza o toque configurado como alarme no aparelho.
        Uri somAlarme = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (somAlarme == null) {
            somAlarme = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        }
        AudioAttributes atributosSom = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        canal.setSound(somAlarme, atributosSom);

        NotificationManager gerenciador =
                context.getSystemService(NotificationManager.class);
        if (gerenciador != null) {
            gerenciador.createNotificationChannel(canal);
        }
    }
}