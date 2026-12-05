package com.example.medilembrete;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationManagerCompat;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.GeradorDeDoses;
import com.example.medilembrete.data.entity.Horario;
import com.example.medilembrete.data.entity.Medicamento;


/**
 * Responsável por criar e cancelar os alarmes do Android para cada horário
 * cadastrado. As consultas ao Room acontecem em uma thread de trabalho.
 */
public final class AgendadorNotificacoes {

    private static final String TAG = "AgendadorNotificacoes";

    private AgendadorNotificacoes() {
    }

    /**
     * Recria o próximo alarme de cada horário de medicamento ativo.
     * É chamado ao abrir o app, após salvar alterações e após reiniciar o aparelho.
     */
    public static void reagendarTodos(Context context) {
        Context app = context.getApplicationContext();
        AppDatabase.executor.execute(() -> {
            try {
                reagendarTodosSync(app);
            } catch (RuntimeException erro) {
                Log.e(TAG, "Falha ao reagendar lembretes", erro);
            }
        });
    }

    static void reagendarTodosSync(Context context) {
        AppDatabase database = AppDatabase.getInstance(context);
        long agora = System.currentTimeMillis();
        for (Medicamento medicamento : database.medicamentoDao()
                .listarAtivosNoPeriodoSync(agora, Long.MAX_VALUE)) {
            agendarHorarios(context, database, medicamento, agora);
        }
    }

    static void reagendarMedicamentoSync(Context context, long medicamentoId) {
        AppDatabase database = AppDatabase.getInstance(context);
        Medicamento medicamento = database.medicamentoDao().buscarPorIdSync(medicamentoId);
        if (medicamento == null) {
            throw new IllegalStateException("Medicamento não encontrado para agendar.");
        }
        agendarHorarios(context, database, medicamento, System.currentTimeMillis());
    }

    private static void agendarHorarios(
            Context context, AppDatabase database, Medicamento medicamento, long agora
    ) {
        for (Horario horario : database.horarioDao().listarPorMedicamentoSync(medicamento.getId())) {
            agendarProximaOcorrencia(context, medicamento, horario.getHorario(), agora);
        }
    }

    static boolean podeAgendarExato(Context context) {
        AlarmManager manager = context.getSystemService(AlarmManager.class);
        return manager != null && podeAgendarExato(manager);
    }

    private static boolean podeAgendarExato(AlarmManager manager) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms();
    }

    static void agendarProximaOcorrencia(
            Context context, Medicamento medicamento, String horario, long agora
    ) {
        try {
            Long proximo = GeradorDeDoses.proximaOcorrencia(
                    agora, medicamento.getDataInicio(), medicamento.getDataFim(), horario);
            if (proximo != null) {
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
        Intent intent = intentDeAlarme(context, medicamento.getId(), horario, null);
        intent.putExtra("medicamento_id", medicamento.getId());
        intent.putExtra("nome", medicamento.getNome());
        intent.putExtra("dosagem", valorOuVazio(medicamento.getDosagem()));
        intent.putExtra("forma", medicamento.getForma());
        intent.putExtra("quantidade", String.valueOf(medicamento.getQuantidadePorDose()));
        intent.putExtra("observacoes", valorOuVazio(medicamento.getObservacoes()));
        intent.putExtra("horario", horario);
        intent.putExtra("instante", instante);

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
            throw new IllegalStateException("AlarmManager indisponível.");
        }

        // A versão anterior identificava o alarme apenas pelo request code.
        cancelarLegado(context, alarmManager, requestCode);
        agendarNoSistema(context, alarmManager, instante, pendingIntent);
        Log.i(TAG, "Alarme agendado: " + medicamento.getId() + " / " + instante);
    }

    /**
     * Trata o lembrete solicitado pela pessoa como alarme visível e pontual, inclusive em repouso.
     * Sem o acesso a alarmes exatos, o Android pode adiar a entrega do lembrete.
     */
    static void agendarNoSistema(
            Context context,
            AlarmManager alarmManager,
            long instante,
            PendingIntent pendingIntent
    ) {
        if (podeAgendarExato(alarmManager)) {
            try {
                PendingIntent abrirAgenda = PendingIntent.getActivity(
                        context, 0, new Intent(context, MainActivity.class)
                                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP),
                        PendingIntent.FLAG_IMMUTABLE);
                alarmManager.setAlarmClock(
                        new AlarmManager.AlarmClockInfo(instante, abrirAgenda), pendingIntent);
                return;
            } catch (SecurityException erro) {
                Log.w(TAG, "Permissão de alarme exato indisponível; usando alternativa.", erro);
            }
        }

        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, instante, pendingIntent);
    }

    /**
     * Cancela os horários anteriores de um medicamento antes de editar ou excluir.
     * A identidade do PendingIntent é composta pelo ID do medicamento e pelo horário.
     */
    public static void cancelar(Context context, Medicamento medicamento) {
        if (medicamento == null) {
            return;
        }

        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }

        try {
            for (String horario : GeradorDeDoses.horariosDoCiclo(
                    medicamento.getHorarioInicial(), medicamento.getIntervaloHoras())) {
                int requestCode = gerarRequestCode(medicamento.getId(), horario);
                cancelarAlarme(context, alarmManager, medicamento.getId(), horario, null);
                cancelarAlarme(context, alarmManager, medicamento.getId(), horario,
                        LembreteReceiver.ACAO_DISPARO_ADIADO);
                cancelarLegado(context, alarmManager, requestCode);
                // Cancela também o adiamento criado por instalações anteriores.
                cancelarLegado(context, alarmManager, requestCode ^ 0x5F3759DF);
                NotificationManagerCompat notificacoes = NotificationManagerCompat.from(context);
                notificacoes.cancel(tagDoHorario(medicamento.getId(), horario), requestCode);
                notificacoes.cancel(requestCode);
            }
        } catch (IllegalArgumentException erro) {
            Log.w(TAG, "Não foi possível reconstruir os horários anteriores", erro);
        }
        NotificacaoUtils.cancelarDoMedicamento(context, medicamento.getId());
    }

    static Intent intentDeAlarme(Context context, long medicamentoId, String horario, String acao) {
        return new Intent(context, LembreteReceiver.class)
                .setAction(acao)
                .setData(new Uri.Builder()
                        .scheme("medilembrete")
                        .authority("horario")
                        .appendPath(Long.toString(medicamentoId))
                        .appendPath(horario)
                        .build());
    }

    static String tagDoHorario(long medicamentoId, String horario) {
        return medicamentoId + "|" + horario;
    }

    static void cancelarAlarme(
            Context context, AlarmManager alarmManager, long medicamentoId, String horario, String acao
    ) {
        cancelar(context, alarmManager, gerarRequestCode(medicamentoId, horario),
                intentDeAlarme(context, medicamentoId, horario, acao));
    }

    private static void cancelarLegado(Context context, AlarmManager alarmManager, int requestCode) {
        cancelar(context, alarmManager, requestCode, new Intent(context, LembreteReceiver.class));
    }

    private static void cancelar(Context context, AlarmManager alarmManager, int requestCode, Intent intent) {
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context, requestCode, intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent);
            pendingIntent.cancel();
        }
    }

    static int gerarRequestCode(long medicamentoId, String horario) {
        return tagDoHorario(medicamentoId, horario).hashCode();
    }

    private static String valorOuVazio(String valor) {
        return valor == null ? "" : valor;
    }
}