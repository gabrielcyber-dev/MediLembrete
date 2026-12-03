package com.example.medilembrete;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationManagerCompat;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.entity.Horario;
import com.example.medilembrete.data.entity.Medicamento;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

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

        AppDatabase.executor.execute(() -> reagendarTodosSync(contextoSeguro));
    }

    static void reagendarTodosSync(Context contextoSeguro) {
            AppDatabase database = AppDatabase.getInstance(contextoSeguro);
            Calendar agora = Calendar.getInstance();

            long inicioPeriodo = inicioDoDia(agora);
            Calendar fimPeriodo = (Calendar) agora.clone();
            fimPeriodo.add(Calendar.DAY_OF_MONTH, 2);

            List<Medicamento> medicamentos = database.medicamentoDao()
                    .listarAtivosNoPeriodoSync(
                            inicioPeriodo,
                            fimPeriodo.getTimeInMillis()
                    );

            for (Medicamento medicamento : medicamentos) {
                List<Horario> horarios = database.horarioDao()
                        .listarPorMedicamentoSync(medicamento.getId());

                for (Horario horario : horarios) {
                    agendarProximaOcorrencia(
                            contextoSeguro, medicamento, horario.getHorario(), agora
                    );
                }
            }
    }

    private static void agendarProximaOcorrencia(
            Context context,
            Medicamento medicamento,
            String horario,
            Calendar agora
    ) {
        try {
            String[] partes = horario.split(":");
            Calendar proximo = (Calendar) agora.clone();

            proximo.set(Calendar.HOUR_OF_DAY, Integer.parseInt(partes[0]));
            proximo.set(Calendar.MINUTE, Integer.parseInt(partes[1]));
            proximo.set(Calendar.SECOND, 0);
            proximo.set(Calendar.MILLISECOND, 0);

            if (proximo.getTimeInMillis() <= System.currentTimeMillis()) {
                proximo.add(Calendar.DAY_OF_MONTH, 1);
            }

            Long dataFim = medicamento.getDataFim();
            if (dataFim != null && proximo.getTimeInMillis() > dataFim) {
                return;
            }

            agendar(context, medicamento, horario, proximo.getTimeInMillis());
        } catch (NumberFormatException erro) {
            Log.w(TAG, "Horário inválido ignorado: " + horario, erro);
        } catch (IndexOutOfBoundsException erro) {
            Log.w(TAG, "Formato de horário inválido: " + horario, erro);
        }
    }

    static void agendar(
            Context context,
            Medicamento medicamento,
            String horario,
            long instante
    ) {
        Intent intent = new Intent(context, LembreteReceiver.class);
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
            Log.w(TAG, "AlarmManager indisponível; lembrete não agendado.");
            return;
        }

        agendarNoSistema(alarmManager, instante, pendingIntent);
    }

    /**
     * Usa alarme exato quando o usuário autorizou. Se a autorização não existir
     * ou for revogada durante a operação, utiliza a alternativa menos precisa.
     */
    private static void agendarNoSistema(
            AlarmManager alarmManager,
            long instante,
            PendingIntent pendingIntent
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                || alarmManager.canScheduleExactAlarms()) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, instante, pendingIntent);
                } else {
                    alarmManager.setExact(AlarmManager.RTC_WAKEUP, instante, pendingIntent);
                }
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

    /**
     * Cancela os horários anteriores de um medicamento antes de editar ou excluir.
     * A identidade do PendingIntent é composta pelo ID do medicamento e pelo horário.
     */
    public static void cancelar(Context context, Medicamento medicamento) {
        if (medicamento == null) {
            return;
        }

        int intervalo = medicamento.getIntervaloHoras();
        if (intervalo <= 0 || 24 % intervalo != 0) {
            return;
        }

        String[] partes = medicamento.getHorarioInicial().split(":");
        int minutosIniciais = Integer.parseInt(partes[0]) * 60
                + Integer.parseInt(partes[1]);
        int quantidadeHorarios = 24 / intervalo;

        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

        if (alarmManager == null) {
            return;
        }

        LembreteReceiver.pararVibracao(context);

        for (int indice = 0; indice < quantidadeHorarios; indice++) {
            int totalMinutos = (minutosIniciais + indice * intervalo * 60) % 1440;
            String horario = String.format(
                    Locale.getDefault(),
                    "%02d:%02d",
                    totalMinutos / 60,
                    totalMinutos % 60
            );

            Intent intent = new Intent(context, LembreteReceiver.class);
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    context,
                    gerarRequestCode(medicamento.getId(), horario),
                    intent,
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE
            );

            if (pendingIntent != null) {
                alarmManager.cancel(pendingIntent);
                pendingIntent.cancel();
            }

            // Remove também um aviso que já esteja visível para este horário.
            NotificationManagerCompat.from(context).cancel(
                    gerarRequestCode(medicamento.getId(), horario)
            );
        }
    }

    private static int gerarRequestCode(long medicamentoId, String horario) {
        return (medicamentoId + "|" + horario).hashCode();
    }

    private static long inicioDoDia(Calendar calendario) {
        Calendar inicio = (Calendar) calendario.clone();
        inicio.set(Calendar.HOUR_OF_DAY, 0);
        inicio.set(Calendar.MINUTE, 0);
        inicio.set(Calendar.SECOND, 0);
        inicio.set(Calendar.MILLISECOND, 0);
        return inicio.getTimeInMillis();
    }

    private static String valorOuVazio(String valor) {
        return valor == null ? "" : valor;
    }
}