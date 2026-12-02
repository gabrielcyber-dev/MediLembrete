package com.example.medilembrete;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

public final class NotificacaoUtils {
    // ID novo para aplicar as configuracoes de alarme sem herdar o canal antigo.
    public static final String CHANNEL_ID = "medicamentos_alarme_v2";
    private NotificacaoUtils() {}

    public static void criarCanal(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel canal = new NotificationChannel(
                    CHANNEL_ID, "Alarmes de medicamentos",
                    NotificationManager.IMPORTANCE_HIGH);
            canal.setDescription("Alarmes sonoros e vibratorios dos horarios de medicamentos");
            canal.enableVibration(true);
            canal.setVibrationPattern(new long[]{0, 900, 450, 900, 450});
            Uri som = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            AudioAttributes atributos = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            canal.setSound(som, atributos);
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(canal);
        }
    }
}