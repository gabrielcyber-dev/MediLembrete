package com.example.medilembrete;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.entity.RegistroDose;
import com.example.medilembrete.data.entity.StatusDose;

public class LembreteReceiver extends BroadcastReceiver {
    public static final String ACAO_TOMADO = "com.example.medilembrete.TOMADO";
    public static final String ACAO_ADIAR = "com.example.medilembrete.ADIAR";
    private static final long[] VIBRACAO = {0, 900, 450, 900, 450};

    @Override public void onReceive(Context context, Intent intent) {
        long id = intent.getLongExtra("medicamento_id", -1);
        long instante = intent.getLongExtra("instante", System.currentTimeMillis());
        String horario = intent.getStringExtra("horario");
        int notificationId = (int)(id * 31 + (horario == null ? 0 : horario.hashCode()));

        if (ACAO_TOMADO.equals(intent.getAction())) {
            pararVibracao(context);
            NotificationManagerCompat.from(context).cancel(notificationId);
            if (id >= 0) AppDatabase.executor.execute(() ->
                    AppDatabase.getInstance(context).registroDoseDao()
                            .marcarDoseDoAlarmeComoTomada(id, instante, System.currentTimeMillis()));
            return;
        }
        if (ACAO_ADIAR.equals(intent.getAction())) {
            pararVibracao(context);
            NotificationManagerCompat.from(context).cancel(notificationId);
            agendarAdiado(context, intent);
            return;
        }

        NotificacaoUtils.criarCanal(context);
        if (id >= 0) {
            AppDatabase.executor.execute(() -> AppDatabase.getInstance(context)
                    .registroDoseDao().inserirSeNaoExistir(
                            new RegistroDose(id, instante, null, StatusDose.PENDENTE)));
        }
        String nome = intent.getStringExtra("nome");
        String dosagem = intent.getStringExtra("dosagem");

        Intent tela = new Intent(context, AlarmeActivity.class);
        tela.putExtras(intent);
        tela.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP |
                Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent telaPendente = PendingIntent.getActivity(context, notificationId, tela,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        PendingIntent tomado = acaoPendente(context, intent, ACAO_TOMADO, notificationId + 1);
        PendingIntent adiar = acaoPendente(context, intent, ACAO_ADIAR, notificationId + 2);
        String texto = (dosagem == null || dosagem.trim().isEmpty())
                ? "Está na hora de tomar seu medicamento" : "Dosagem: " + dosagem;

        NotificationCompat.Builder n = new NotificationCompat.Builder(context, NotificacaoUtils.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_medication)
                .setContentTitle("Hora do medicamento: " + (nome == null ? "MedLembrete" : nome))
                .setContentText(texto)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(texto + " • Horário: " + horario))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(false)
                .setFullScreenIntent(telaPendente, true)
                .setContentIntent(telaPendente)
                .addAction(R.drawable.ic_medication, "Tomado", tomado)
                .addAction(R.drawable.ic_clock, "Adiar 5 min", adiar);

        try {
            NotificationManagerCompat.from(context).notify(notificationId, n.build());
            iniciarVibracao(context);
        } catch (SecurityException permissaoNegada) { }
        AgendadorNotificacaoProxima.reagendar(context, intent);
    }

    private static PendingIntent acaoPendente(Context c, Intent original, String action, int request) {
        Intent i = new Intent(c, LembreteReceiver.class);
        i.setAction(action);
        i.putExtras(original);
        return PendingIntent.getBroadcast(c, request, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void agendarAdiado(Context c, Intent original) {
        Intent i = new Intent(c, LembreteReceiver.class);
        i.putExtras(original);
        i.setAction(null);
        long novoInstante = System.currentTimeMillis() + 5 * 60 * 1000L;
        i.putExtra("instante", novoInstante);
        int request = (int)(original.getLongExtra("medicamento_id", -1) * 31 +
                String.valueOf(original.getStringExtra("horario")).hashCode());
        PendingIntent pi = PendingIntent.getBroadcast(c, request, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am = (AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && am.canScheduleExactAlarms())
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, novoInstante, pi);
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, novoInstante, pi);
            else am.set(AlarmManager.RTC_WAKEUP, novoInstante, pi);
        }
    }

    private static void iniciarVibracao(Context c) {
        Vibrator v = obterVibrador(c);
        if (v == null || !v.hasVibrator()) return;
        if (Build.VERSION.SDK_INT >= 26)
            v.vibrate(VibrationEffect.createWaveform(VIBRACAO, 0));
        else v.vibrate(VIBRACAO, 0);
    }

    private static void pararVibracao(Context c) {
        Vibrator v = obterVibrador(c);
        if (v != null) v.cancel();
    }

    private static Vibrator obterVibrador(Context c) {
        if (Build.VERSION.SDK_INT >= 31) {
            VibratorManager vm = (VibratorManager)c.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            return vm == null ? null : vm.getDefaultVibrator();
        }
        return (Vibrator)c.getSystemService(Context.VIBRATOR_SERVICE);
    }
}