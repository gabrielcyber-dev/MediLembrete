package com.example.medilembrete;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.entity.RegistroDose;
import com.example.medilembrete.data.entity.StatusDose;

/**
 * Recebe o disparo do AlarmManager e também os botões da notificação.
 *
 * A notificação usa o heads-up padrão do Android. A tela completa só é aberta
 * quando o usuário toca no aviso; a tela bloqueada usa a versão pública genérica.
 */
public class LembreteReceiver extends BroadcastReceiver {

    public static final String ACAO_TOMADO = "com.example.medilembrete.TOMADO";
    public static final String ACAO_ADIAR = "com.example.medilembrete.ADIAR";
    public static final String ACAO_DISPENSADO = "com.example.medilembrete.DISPENSADO";

    private static final long[] PADRAO_VIBRACAO = {0, 900, 450, 900, 450};
    private static final long CINCO_MINUTOS_MS = 5 * 60 * 1000L;

    @Override
    public void onReceive(Context context, Intent intent) {
        android.util.Log.i("MedLembreteAlarm", "Broadcast recebido: " + intent.getAction());
        final PendingResult resultado = goAsync();
        final Context app = context.getApplicationContext();
        AppDatabase.executor.execute(() -> {
            try { processar(app, intent); }
            catch (RuntimeException erro) { android.util.Log.e("MedLembreteAlarm", "Falha no lembrete", erro); }
            finally { resultado.finish(); }
        });
    }

    private void processar(Context context, Intent intent) {
        long medicamentoId = intent.getLongExtra("medicamento_id", -1);
        long instante = intent.getLongExtra("instante", System.currentTimeMillis());
        String horario = intent.getStringExtra("horario");
        int notificationId = gerarIdNotificacao(medicamentoId, horario);

        if (ACAO_DISPENSADO.equals(intent.getAction())) {
            marcarComoPerdido(context, medicamentoId, instante);
            pararVibracao(context);
            return;
        }

        if (ACAO_TOMADO.equals(intent.getAction())) {
            marcarComoTomado(context, medicamentoId, instante);
            encerrarAlerta(context, notificationId);
            return;
        }

        if (ACAO_ADIAR.equals(intent.getAction())) {
            encerrarAlerta(context, notificationId);
            agendarAdiado(context, intent);
            return;
        }

        exibirLembrete(context, intent, notificationId);
        // O próximo horário diário é independente do adiamento de cinco minutos.
        if (!intent.getBooleanExtra("adiado", false)) AgendadorNotificacaoProxima.reagendar(context, intent);
    }

    private void exibirLembrete(Context context, Intent origem, int notificationId) {
        NotificacaoUtils.criarCanal(context);

        long medicamentoId = origem.getLongExtra("medicamento_id", -1);
        long instante = origem.getLongExtra("instante", System.currentTimeMillis());

        // Garante que a dose exista no histórico mesmo se a geração diária ainda não ocorreu.
        if (medicamentoId >= 0) {
            try {
                AppDatabase.getInstance(context).registroDoseDao().inserirSeNaoExistir(
                        new RegistroDose(medicamentoId, instante, null, StatusDose.PENDENTE));
            } catch (RuntimeException erro) {
                // Uma falha de persistência não deve impedir o aviso de medicamento.
                android.util.Log.e("MedLembreteAlarm", "Falha ao registrar dose", erro);
            }
        }

        String nome = valorOuPadrao(origem.getStringExtra("nome"), "Seu medicamento");
        String forma = valorOuPadrao(origem.getStringExtra("forma"), "Medicamento");
        String dosagem = valorOuPadrao(origem.getStringExtra("dosagem"), "Confira a dosagem cadastrada");
        String horario = valorOuPadrao(origem.getStringExtra("horario"), "--:--");
        String quantidade = origem.getStringExtra("quantidade");

        Intent abrirTela = new Intent(context, AlarmeActivity.class);
        abrirTela.putExtras(origem);
        abrirTela.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        PendingIntent telaPendente = PendingIntent.getActivity(
                context,
                notificationId,
                abrirTela,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        PendingIntent acaoTomado = criarAcaoPendente(
                context, origem, ACAO_TOMADO, notificationId + 1
        );
        PendingIntent acaoAdiar = criarAcaoPendente(
                context, origem, ACAO_ADIAR, notificationId + 2
        );
        PendingIntent acaoDispensada = criarAcaoPendente(
                context, origem, ACAO_DISPENSADO, notificationId + 3
        );

        String resumo = forma + " • " + dosagem;
        if (quantidade != null && !quantidade.trim().isEmpty()) {
            resumo += " • " + quantidade;
        }

        NotificationCompat.Builder notificacao =
                new NotificationCompat.Builder(context, NotificacaoUtils.CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_medication)
                        .setContentTitle("Hora do medicamento: " + nome)
                        .setContentText(resumo)
                        .setStyle(new NotificationCompat.BigTextStyle()
                                .setBigContentTitle(nome)
                                .bigText(resumo + "\nHorário programado: " + horario))
                        .setColor(0xFF1A4FBF)
                        .setPriority(NotificationCompat.PRIORITY_MAX)
                        .setOnlyAlertOnce(false)
                        .setCategory(NotificationCompat.CATEGORY_ALARM)
                        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                        .setPublicVersion(new NotificationCompat.Builder(context, NotificacaoUtils.CHANNEL_ID)
                                .setSmallIcon(R.drawable.ic_medication)
                                .setContentTitle("MedLembrete")
                                .setContentText("Hora do seu medicamento")
                                .build())
                        // O aviso pode sair da faixa flutuante, mas permanece na central
                        // até uma ação ou remoção explícita pelo usuário.
                        .setOngoing(false)
                        .setAutoCancel(false)
                        .setDeleteIntent(acaoDispensada)
                        .setContentIntent(telaPendente)
                        .addAction(R.drawable.ic_medication, "Tomado", acaoTomado)
                        .addAction(R.drawable.ic_clock, "Adiar 5 min", acaoAdiar);

        try {
            NotificationManagerCompat manager = NotificationManagerCompat.from(context);
            if (!manager.areNotificationsEnabled()) {
                android.util.Log.w("MedLembreteAlarm", "Notificações desabilitadas pelo sistema");
                return;
            }
            manager.notify(notificationId, notificacao.build());
            android.util.Log.i("MedLembreteAlarm", "Notificação publicada: " + notificationId);
            acenderTela(context);
            iniciarVibracao(context);
        } catch (SecurityException permissaoNegada) {
            android.util.Log.e("MedLembreteAlarm", "Permissão de notificação negada", permissaoNegada);
        }
    }

    private void marcarComoPerdido(Context context, long medicamentoId, long instante) {
        if (medicamentoId < 0) return;
        AppDatabase.getInstance(context).registroDoseDao().registrarDoseComoPerdida(medicamentoId, instante);
    }

    private void marcarComoTomado(Context context, long medicamentoId, long instante) {
        if (medicamentoId < 0) {
            return;
        }

        AppDatabase.getInstance(context).registroDoseDao().registrarDoseComoTomada(medicamentoId, instante, System.currentTimeMillis());
    }

    private void encerrarAlerta(Context context, int notificationId) {
        pararVibracao(context);
        NotificationManagerCompat.from(context).cancel(notificationId);
    }

    private void agendarAdiado(Context context, Intent origem) {
        Intent lembreteAdiado = new Intent(context, LembreteReceiver.class);
        lembreteAdiado.putExtras(origem);
        lembreteAdiado.setAction(null);

        long novoInstante = System.currentTimeMillis() + CINCO_MINUTOS_MS;
        lembreteAdiado.putExtra("adiado", true);

        // Request code exclusivo: o adiamento não pode sobrescrever o alarme diário.
        int requestCode = gerarIdNotificacao(
                origem.getLongExtra("medicamento_id", -1),
                origem.getStringExtra("horario")
        ) ^ 0x5F3759DF;

        PendingIntent pendente = PendingIntent.getBroadcast(
                context,
                requestCode,
                lembreteAdiado,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        if (alarmManager == null) {
            return;
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                || alarmManager.canScheduleExactAlarms()) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, novoInstante, pendente);
                else alarmManager.setExact(AlarmManager.RTC_WAKEUP, novoInstante, pendente);
                return;
            } catch (SecurityException permissaoRevogada) {
                // A permissão pode mudar entre a consulta e o agendamento.
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            // Alternativa do sistema: pode sofrer pequenos atrasos de economia de bateria.
            alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, novoInstante, pendente
            );
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, novoInstante, pendente);
        }
    }

    private PendingIntent criarAcaoPendente(
            Context context, Intent origem, String acao, int requestCode
    ) {
        Intent acaoIntent = new Intent(context, LembreteReceiver.class);
        acaoIntent.setAction(acao);
        acaoIntent.putExtras(origem);

        return PendingIntent.getBroadcast(
                context,
                requestCode,
                acaoIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    @SuppressWarnings("deprecation")
    private void acenderTela(Context context) {
        PowerManager gerenciador =
                (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        if (gerenciador == null) return;

        PowerManager.WakeLock bloqueio = gerenciador.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK
                        | PowerManager.ACQUIRE_CAUSES_WAKEUP
                        | PowerManager.ON_AFTER_RELEASE,
                "MedLembrete:Alerta"
        );
        // Acende a tela por poucos segundos sem abrir o conteúdo do medicamento
        // sobre a tela bloqueada. A notificação pública continua protegendo os dados.
        bloqueio.acquire(5_000L);
    }

    private void iniciarVibracao(Context context) {
        Vibrator vibrator = obterVibrador(context);
        if (vibrator == null || !vibrator.hasVibrator()) {
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createWaveform(PADRAO_VIBRACAO, 0));
        } else {
            vibrator.vibrate(PADRAO_VIBRACAO, 0);
        }
    }

    static void pararVibracao(Context context) {
        Vibrator vibrator = obterVibrador(context);
        if (vibrator != null) {
            vibrator.cancel();
        }
    }

    private static Vibrator obterVibrador(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibratorManager manager =
                    (VibratorManager) context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            return manager == null ? null : manager.getDefaultVibrator();
        }

        return (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
    }

    private int gerarIdNotificacao(long medicamentoId, String horario) {
        return (Long.toString(medicamentoId) + "|" + valorOuPadrao(horario, ""))
                .hashCode();
    }

    private String valorOuPadrao(String valor, String padrao) {
        return valor == null || valor.trim().isEmpty() ? padrao : valor;
    }
}