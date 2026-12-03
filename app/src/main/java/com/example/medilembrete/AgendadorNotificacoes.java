package com.example.medilembrete;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationManagerCompat;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.GeradorDeDoses;
import com.example.medilembrete.data.entity.Horario;
import com.example.medilembrete.data.entity.Medicamento;

import java.util.List;

/**
 * Responsável por criar e cancelar os alarmes do Android para cada horário
 * cadastrado. As consultas ao Room acontecem em uma thread de trabalho.
 */
public final class AgendadorNotificacoes {

    private static final String TAG = "AgendadorNotificacoes";

    private AgendadorNotificacoes() {
        // Classe utilitária: não deve ser instanciada.
    }

    /**
     * Recria o próximo alarme de cada horário de medicamento ativo.
     * É chamado ao abrir o app, após salvar alterações e após reiniciar o aparelho.
     */
    public static void reagendarTodos(Context context) {
        Context contextoSeguro = context.getApplicationContext();
        AppDatabase.executor.execute(() -> reagendarAgora(contextoSeguro));
    }

    static void reagendarAgora(Context context) {
        AppDatabase database = AppDatabase.getInstance(context);
        long agora = System.currentTimeMillis();
        for (Medicamento medicamento : database.medicamentoDao()
                .listarAtivosNoPeriodoSync(agora, Long.MAX_VALUE)) {
            for (Horario horario : database.horarioDao().listarPorMedicamentoSync(medicamento.getId())) {
                agendarProximaOcorrencia(context, medicamento, horario.getHorario(), agora);
            }
        }
    }

    static void agendarProximaOcorrencia(
            Context context, Medicamento medicamento, String horario, long depoisDe
    ) {
        try {
            long limite = Math.max(depoisDe, medicamento.getDataInicio() - 1);
            long proximo = GeradorDeDoses.instanteDaDose(limite, horario);
            if (proximo <= limite) {
                proximo = GeradorDeDoses.instanteDaDose(
                        GeradorDeDoses.inicioDoDiaSeguinte(limite), horario);
            }
            if (GeradorDeDoses.tratamentoAtivoEm(
                    medicamento.getDataInicio(), medicamento.getDataFim(), proximo)) {
                agendar(context, medicamento, horario, proximo);
            }
        } catch (IllegalArgumentException erro) {
            Log.w(TAG, "Horário inválido ignorado: " + horario, erro);
        }
    }

    static void agendar(
            Context context,
            Medicamento medicamento,
            String horario,
            long instante
    ) {
        Intent intent = dadosDoLembrete(context, medicamento, horario, instante);
        int requestCode = gerarRequestCode(medicamento.getId(), horario);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        if (alarmManager == null) {
            Log.w(TAG, "AlarmManager indisponível; lembrete não agendado.");
            return;
        }

        agendarNoSistema(context, alarmManager, instante, pendingIntent);
    }

    static Intent dadosDoLembrete(
            Context context, Medicamento medicamento, String horario, long instante
    ) {
        Intent intent = new Intent(context, LembreteReceiver.class);
        intent.putExtra("medicamento_id", medicamento.getId());
        intent.putExtra("nome", medicamento.getNome());
        intent.putExtra("dosagem", valorOuVazio(medicamento.getDosagem()));
        intent.putExtra("forma", medicamento.getForma());
        intent.putExtra("quantidade", medicamento.formatarQuantidadePorDose());
        intent.putExtra("observacoes", valorOuVazio(medicamento.getObservacoes()));
        intent.putExtra("horario", horario);
        intent.putExtra("instante", instante);

        return intent;
    }

    /**
     * Usa alarme exato quando o usuário autorizou. Se a autorização não existir
     * ou for revogada durante a operação, utiliza a alternativa menos precisa.
     */
    private static void agendarNoSistema(
            Context context,
            AlarmManager alarmManager,
            long instante,
            PendingIntent pendingIntent
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                || alarmManager.canScheduleExactAlarms()) {
            try {
                alarmManager.setAlarmClock(new AlarmManager.AlarmClockInfo(
                        instante, abrirAplicativo(context)), pendingIntent);
                return;
            } catch (SecurityException erro) {
                Log.w(TAG, "Permissão de alarme exato indisponível; usando alternativa.", erro);
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, instante, pendingIntent
            );
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, instante, pendingIntent);
        }
    }

    static PendingIntent abrirAplicativo(Context context) {
        return PendingIntent.getActivity(context, 0, new Intent(context, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
    }

    /** Cancela os lembretes regulares e adiados dos horários anteriores. */
    public static void cancelar(Context context, long medicamentoId, List<Horario> horarios) {
        AlarmManager alarmManager = context.getSystemService(AlarmManager.class);
        for (Horario anterior : horarios) {
            String horario = anterior.getHorario();
            Intent intent = new Intent(context, LembreteReceiver.class);
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    context,
                    gerarRequestCode(medicamentoId, horario),
                    intent,
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE
            );

            if (pendingIntent != null && alarmManager != null) {
                alarmManager.cancel(pendingIntent);
                pendingIntent.cancel();
            }

            cancelarAdiamento(context, medicamentoId, horario);
            int notificacao = gerarRequestCode(medicamentoId, horario);
            AlarmeService.encerrar(notificacao);
            NotificationManagerCompat.from(context).cancel(notificacao);
        }
    }

    private static int gerarRequestCode(long medicamentoId, String horario) {
        return (medicamentoId + "|" + horario).hashCode();
    }

    static void cancelarAdiamento(Context context, long medicamentoId, String horario) {
        Intent intent = new Intent(context, LembreteReceiver.class)
                .setAction(LembreteReceiver.ACAO_ADIADO);
        int codigo = gerarRequestCode(medicamentoId, horario) ^ LembreteReceiver.CHAVE_ADIAMENTO;
        PendingIntent pendente = PendingIntent.getBroadcast(
                context, codigo, intent, PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager alarmManager = context.getSystemService(AlarmManager.class);
        if (pendente != null && alarmManager != null) {
            alarmManager.cancel(pendente);
            pendente.cancel();
        }
    }

    private static String valorOuVazio(String valor) {
        return valor == null ? "" : valor;
    }
}