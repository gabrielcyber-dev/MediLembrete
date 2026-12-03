package com.example.medilembrete;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.GeradorDeDoses;
import com.example.medilembrete.data.entity.Medicamento;
import com.example.medilembrete.data.entity.RegistroDose;
import com.example.medilembrete.data.entity.StatusDose;

/**
 * Recebe o disparo do AlarmManager e também os botões da notificação.
 *
 * Valida a dose no banco antes de agir sobre um alarme ou uma notificação.
 */
public class LembreteReceiver extends BroadcastReceiver {

    public static final String ACAO_TOMADO = "com.example.medilembrete.TOMADO";
    public static final String ACAO_ADIAR = "com.example.medilembrete.ADIAR";

    static final String ACAO_LIMPAR = "com.example.medilembrete.LIMPAR";
    static final String ACAO_ADIADO = "com.example.medilembrete.ADIADO";
    static final int CHAVE_ADIAMENTO = 0x5F3759DF;
    private static final long CINCO_MINUTOS_MS = 5 * 60 * 1000L;

    @Override
    public void onReceive(Context context, Intent intent) {
        long medicamentoId = intent.getLongExtra("medicamento_id", -1);
        long instante = intent.getLongExtra("instante", -1);
        String horario = intent.getStringExtra("horario");
        if (medicamentoId < 0 || instante < 0 || horario == null) {
            return;
        }

        String acao = intent.getAction();
        int notificationId = gerarIdNotificacao(medicamentoId, horario);
        if (ACAO_LIMPAR.equals(acao)) {
            AlarmeService.encerrar(notificationId);
            return;
        }

        PendingResult resultado = goAsync();
        AppDatabase.executor.execute(() -> {
            try {
                AppDatabase database = AppDatabase.getInstance(context);
                Intent dados = database.runInTransaction(() -> {
                    Medicamento medicamento = database.medicamentoDao().buscarPorIdSync(medicamentoId);
                    if (medicamento == null || !GeradorDeDoses.tratamentoAtivoEm(
                            medicamento.getDataInicio(), medicamento.getDataFim(), instante)
                            || !database.horarioDao().contemHorario(medicamentoId, horario)) {
                        return null;
                    }

                    if (acao == null) {
                        AgendadorNotificacaoProxima.reagendar(context, medicamento, horario);
                    }
                    RegistroDose registro = database.registroDoseDao()
                            .buscarDoseNoInstante(medicamentoId, instante);
                    if (ACAO_TOMADO.equals(acao)) {
                        database.registroDoseDao().registrarDoseComoTomada(
                                medicamentoId, instante, System.currentTimeMillis());
                    } else if (registro != null && registro.getStatus() == StatusDose.TOMADO) {
                        return null;
                    } else if (!ACAO_ADIAR.equals(acao)) {
                        database.registroDoseDao().inserirSeNaoExistir(new RegistroDose(
                                medicamentoId, instante, null, StatusDose.PENDENTE));
                    }
                    return AgendadorNotificacoes.dadosDoLembrete(
                            context, medicamento, horario, instante);
                });

                new Handler(Looper.getMainLooper()).post(() -> {
                    try {
                        if (ACAO_TOMADO.equals(acao)) {
                            AgendadorNotificacoes.cancelarAdiamento(context, medicamentoId, horario);
                            encerrarAlerta(context, notificationId);
                        } else if (dados == null) {
                            return;
                        } else if (ACAO_ADIAR.equals(acao)) {
                            agendarAdiado(context, dados);
                            encerrarAlerta(context, notificationId);
                        } else {
                            exibirLembrete(context, dados, notificationId);
                        }
                    } finally {
                        resultado.finish();
                    }
                });
            } catch (RuntimeException erro) {
                Log.e("LembreteReceiver", "Falha ao processar a dose.", erro);
                resultado.finish();
            }
        });
    }

    private void exibirLembrete(Context context, Intent origem, int notificationId) {
        NotificacaoUtils.criarCanal(context);

        if (!NotificacaoUtils.lembretesHabilitados(context)) {
            return;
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

        Intent abrirCartao = new Intent(abrirTela);
        abrirCartao.setAction(AlarmeActivity.ACAO_CARTAO);
        PendingIntent cartaoPendente = PendingIntent.getActivity(
                context, notificationId, abrirCartao,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent limpar = criarAcaoPendente(
                context, origem, ACAO_LIMPAR, notificationId);
        PendingIntent acaoTomado = criarAcaoPendente(
                context, origem, ACAO_TOMADO, notificationId + 1
        );
        PendingIntent acaoAdiar = criarAcaoPendente(
                context, origem, ACAO_ADIAR, notificationId + 2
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
                        .setDefaults(Build.VERSION.SDK_INT < Build.VERSION_CODES.O
                                ? NotificationCompat.DEFAULT_LIGHTS : 0)
                        .setOnlyAlertOnce(false)
                        .setCategory(NotificationCompat.CATEGORY_ALARM)
                        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                        .setDeleteIntent(limpar)
                        .setFullScreenIntent(cartaoPendente, true)
                        .setAutoCancel(false)
                        .setContentIntent(telaPendente)
                        .addAction(R.drawable.ic_medication, "Tomado", acaoTomado)
                        .addAction(R.drawable.ic_clock, "Adiar 5 min", acaoAdiar);

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notificacao.build());
            AlarmeService.iniciar(context, notificationId);
        } catch (SecurityException permissaoNegada) {
            // A permissão pode ser revogada pelo usuário entre o agendamento e o disparo.
        }
    }

    private void encerrarAlerta(Context context, int notificationId) {
        AlarmeService.encerrar(notificationId);
        NotificationManagerCompat.from(context).cancel(notificationId);
    }

    private void agendarAdiado(Context context, Intent origem) {
        Intent lembreteAdiado = new Intent(context, LembreteReceiver.class);
        lembreteAdiado.putExtras(origem);
        lembreteAdiado.setAction(ACAO_ADIADO);

        long novoInstante = System.currentTimeMillis() + CINCO_MINUTOS_MS;

        // Request code exclusivo: o adiamento não pode sobrescrever o alarme diário.
        int requestCode = gerarIdNotificacao(
                origem.getLongExtra("medicamento_id", -1),
                origem.getStringExtra("horario")
        ) ^ CHAVE_ADIAMENTO;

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
                alarmManager.setAlarmClock(new AlarmManager.AlarmClockInfo(
                        novoInstante, AgendadorNotificacoes.abrirAplicativo(context)), pendente);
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

    static int gerarIdNotificacao(long medicamentoId, String horario) {
        return (Long.toString(medicamentoId) + "|" + valorOuPadrao(horario, ""))
                .hashCode();
    }

    private static String valorOuPadrao(String valor, String padrao) {
        return valor == null || valor.trim().isEmpty() ? padrao : valor;
    }
}