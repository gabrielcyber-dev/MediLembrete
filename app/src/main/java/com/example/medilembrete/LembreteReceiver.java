package com.example.medilembrete;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.net.Uri;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.GeradorDeDoses;
import com.example.medilembrete.data.dao.RegistroDoseDao;
import com.example.medilembrete.data.entity.Medicamento;
import com.example.medilembrete.data.entity.RegistroDose;
import com.example.medilembrete.data.entity.StatusDose;

/**
 * Recebe o disparo do AlarmManager e também os botões da notificação.
 *
 * A notificação usa o heads-up padrão do Android. A tela completa só é aberta
 * quando o usuário toca no aviso; a tela bloqueada usa a versão pública genérica.
 */
public class LembreteReceiver extends BroadcastReceiver {

    static final String ACAO_DISPARO_ADIADO = "com.example.medilembrete.DISPARO_ADIADO";

    public static final String ACAO_TOMADO = "com.example.medilembrete.TOMADO";
    public static final String ACAO_ADIAR = "com.example.medilembrete.ADIAR";
    public static final String ACAO_DISPENSADO = "com.example.medilembrete.DISPENSADO";

    private static final String TAG = "MedLembreteAlarm";
    private static final long CINCO_MINUTOS_MS = 5 * 60 * 1000L;

    @Override
    public void onReceive(Context context, Intent intent) {
        final PendingResult resultado = goAsync();
        final Context app = context.getApplicationContext();
        AppDatabase.executor.execute(() -> {
            try {
                processar(app, intent);
            } catch (RuntimeException erro) {
                Log.e(TAG, "Falha no lembrete", erro);
            } finally {
                resultado.finish();
            }
        });
    }

    private void processar(Context context, Intent intent) {
        long medicamentoId = intent.getLongExtra("medicamento_id", -1);
        long instante = intent.getLongExtra("instante", -1);
        String horario = intent.getStringExtra("horario");
        if (medicamentoId <= 0 || instante < 0 || horario == null) {
            return;
        }

        AppDatabase database = AppDatabase.getInstance(context);
        Medicamento medicamento = database.medicamentoDao().buscarPorIdSync(medicamentoId);
        if (medicamento == null
                || !GeradorDeDoses.tratamentoAtivoEm(medicamento.getDataInicio(), medicamento.getDataFim(), instante)
                || !GeradorDeDoses.pertenceAoHorario(instante, horario)
                || !database.horarioDao().existeHorario(medicamentoId, horario)) {
            return;
        }

        RegistroDoseDao doses = database.registroDoseDao();
        String tag = AgendadorNotificacoes.tagDoHorario(medicamentoId, horario);
        int notificationId = tag.hashCode();
        String acao = intent.getAction();
        RegistroDose dose = doses.buscarDoseNoInstante(medicamentoId, instante);

        if (ACAO_DISPENSADO.equals(acao)) {
            doses.marcarDoseDoAlarmeComoPerdida(medicamentoId, instante);
            pararVibracao(context);
            return;
        }
        if (ACAO_TOMADO.equals(acao)) {
            if (dose != null) {
                doses.marcarDoseDoAlarmeComoTomada(medicamentoId, instante, System.currentTimeMillis());
                AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
                if (alarmManager != null) {
                    AgendadorNotificacoes.cancelarAlarme(
                            context, alarmManager, medicamentoId, horario, ACAO_DISPARO_ADIADO);
                }
            }
            encerrarAlerta(context, tag, notificationId);
            return;
        }
        if (ACAO_ADIAR.equals(acao)) {
            if (dose != null && dose.getStatus() != StatusDose.TOMADO) {
                agendarAdiado(context, intent, medicamentoId, horario, notificationId);
                encerrarAlerta(context, tag, notificationId);
            }
            return;
        }

        boolean adiado = ACAO_DISPARO_ADIADO.equals(acao) || intent.getBooleanExtra("adiado", false);
        if (!adiado) {
            AgendadorNotificacaoProxima.reagendar(context, medicamento, horario, instante);
        }
        if (dose == null) {
            if (adiado) {
                return;
            }
            doses.inserirSeNaoExistir(new RegistroDose(medicamentoId, instante, null, StatusDose.PENDENTE));
        } else if (dose.getStatus() == StatusDose.TOMADO
                || (!adiado && dose.getStatus() == StatusDose.PERDIDO)) {
            return;
        }
        exibirLembrete(context, intent, tag, notificationId);
    }

    private void exibirLembrete(Context context, Intent origem, String tag, int notificationId) {
        NotificacaoUtils.criarCanal(context);

        String nome = valorOuPadrao(origem.getStringExtra("nome"), "Seu medicamento");
        String forma = valorOuPadrao(origem.getStringExtra("forma"), "Medicamento");
        String dosagem = valorOuPadrao(origem.getStringExtra("dosagem"), "Confira a dosagem cadastrada");
        String horario = valorOuPadrao(origem.getStringExtra("horario"), "--:--");
        String quantidade = origem.getStringExtra("quantidade");

        Intent abrirTela = new Intent(context, AlarmeActivity.class);
        abrirTela.putExtras(origem);
        abrirTela.setData(identidadeDaDose(origem));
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
                        .setDefaults(NotificationCompat.DEFAULT_SOUND)
                        .setVibrate(NotificacaoUtils.PADRAO_VIBRACAO)
                        .setOnlyAlertOnce(true)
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
                Log.w(TAG, "Notificações desabilitadas pelo sistema");
                return;
            }
            manager.notify(tag, notificationId, notificacao.build());
            Log.i(TAG, "Notificação publicada: " + notificationId);
            acenderTela(context);
        } catch (SecurityException permissaoNegada) {
            Log.e(TAG, "Permissão de notificação negada", permissaoNegada);
        }
    }

    private void encerrarAlerta(Context context, String tag, int notificationId) {
        pararVibracao(context);
        NotificationManagerCompat notificacoes = NotificationManagerCompat.from(context);
        notificacoes.cancel(tag, notificationId);
        notificacoes.cancel(notificationId);
    }

    private void agendarAdiado(
            Context context, Intent origem, long medicamentoId, String horario, int requestCode
    ) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }

        // Os extras mantêm o instante original. Somente o disparo muda.
        Intent lembreteAdiado = AgendadorNotificacoes.intentDeAlarme(
                context, medicamentoId, horario, ACAO_DISPARO_ADIADO).putExtras(origem);
        PendingIntent pendente = PendingIntent.getBroadcast(
                context, requestCode, lembreteAdiado,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AgendadorNotificacoes.agendarNoSistema(
                alarmManager, System.currentTimeMillis() + CINCO_MINUTOS_MS, pendente);
    }

    private PendingIntent criarAcaoPendente(
            Context context, Intent origem, String acao, int requestCode
    ) {
        Intent acaoIntent = new Intent(context, LembreteReceiver.class);
        acaoIntent.setAction(acao);
        acaoIntent.setData(identidadeDaDose(origem));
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

    private Uri identidadeDaDose(Intent origem) {
        return new Uri.Builder()
                .scheme("medilembrete")
                .authority("dose")
                .appendPath(Long.toString(origem.getLongExtra("medicamento_id", -1)))
                .appendPath(Long.toString(origem.getLongExtra("instante", -1)))
                .build();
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


    private String valorOuPadrao(String valor, String padrao) {
        return valor == null || valor.trim().isEmpty() ? padrao : valor;
    }
}