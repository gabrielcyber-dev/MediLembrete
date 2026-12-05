package com.example.medilembrete;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.service.notification.StatusBarNotification;

import androidx.annotation.RequiresApi;
import androidx.core.app.NotificationManagerCompat;

/** Centraliza a configuração do canal usado pelos avisos de medicamentos. */
public final class NotificacaoUtils {

    // Um ID novo permite aplicar as configurações atualizadas sem herdar o canal anterior.
    public static final String CHANNEL_ID = "medicamentos_popup_v4";

    static final String ACAO_ALERTA_ENCERRADO = "com.example.medilembrete.ALERTA_ENCERRADO";
    static final String EXTRA_CHAVE_ALERTA = "chave_alerta";

    private static final int ID_AVISO = 0;

    static final long[] PADRAO_VIBRACAO = {0, 900, 450, 900, 450};

    private NotificacaoUtils() {
    }

    static String chaveDaDose(long medicamentoId, long instante) {
        return prefixoDoMedicamento(medicamentoId) + instante;
    }

    private static String prefixoDoMedicamento(long medicamentoId) {
        return "dose:" + medicamentoId + ":";
    }

    static boolean notificacoesPermitidas(Context context) {
        return NotificationManagerCompat.from(context).areNotificationsEnabled();
    }

    static boolean canalPodeExibirNoTopo(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return true;
        }
        NotificationChannel canal = canalAtual(context.getSystemService(NotificationManager.class));
        return canal != null && canal.getImportance() >= NotificationManager.IMPORTANCE_HIGH;
    }

    static boolean canalPermiteVibracao(NotificationManager manager) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return true;
        }
        NotificationChannel canal = canalAtual(manager);
        return canal != null && canal.getImportance() != NotificationManager.IMPORTANCE_NONE
                && canal.shouldVibrate();
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private static NotificationChannel canalAtual(NotificationManager manager) {
        return manager == null ? null : manager.getNotificationChannel(CHANNEL_ID);
    }

    static boolean avisoAtivo(Context context, String chave) {
        return avisoAtivo(context.getSystemService(NotificationManager.class), chave);
    }

    static boolean avisoAtivo(NotificationManager manager, String chave) {
        if (manager == null) {
            return false;
        }
        for (StatusBarNotification aviso : manager.getActiveNotifications()) {
            if (chave.equals(aviso.getTag()) && aviso.getId() == ID_AVISO) {
                return true;
            }
        }
        return false;
    }

    static void publicar(Context context, String chave, Notification aviso) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager != null) {
            manager.notify(chave, ID_AVISO, aviso);
        }
    }

    static void encerrar(Context context, String chave) {
        VibracaoLembretes.encerrar(chave);
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager != null) {
            // A ação de exclusão só é enviada quando o usuário remove o aviso.
            manager.cancel(chave, ID_AVISO);
        }
        avisarCartao(context, chave);
    }

    static void cancelarDoMedicamento(Context context, long medicamentoId) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) {
            return;
        }
        String prefixo = prefixoDoMedicamento(medicamentoId);
        for (StatusBarNotification aviso : manager.getActiveNotifications()) {
            String chave = aviso.getTag();
            if (chave != null && chave.startsWith(prefixo)) {
                encerrar(context, chave);
            }
        }
    }

    private static void avisarCartao(Context context, String chave) {
        context.sendBroadcast(new Intent(ACAO_ALERTA_ENCERRADO)
                .setPackage(context.getPackageName())
                .putExtra(EXTRA_CHAVE_ALERTA, chave));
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

        canal.enableVibration(true);
        canal.setVibrationPattern(PADRAO_VIBRACAO);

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