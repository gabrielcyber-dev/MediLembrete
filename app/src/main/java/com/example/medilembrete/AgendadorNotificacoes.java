package com.example.medilembrete;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.entity.Horario;
import com.example.medilembrete.data.entity.Medicamento;

import java.util.Calendar;
import java.util.List;

public final class AgendadorNotificacoes {
    private AgendadorNotificacoes() {}

    public static void reagendarTodos(Context context) {
        AppDatabase.executor.execute(() -> {
            AppDatabase db = AppDatabase.getInstance(context);
            Calendar agora = Calendar.getInstance();
            long inicio = inicioDia(agora);
            Calendar fimCal = (Calendar) agora.clone();
            fimCal.add(Calendar.DAY_OF_MONTH, 2);
            List<Medicamento> medicamentos =
                    db.medicamentoDao().listarAtivosNoPeriodoSync(inicio, fimCal.getTimeInMillis());

            for (Medicamento medicamento : medicamentos) {
                List<Horario> horarios =
                        db.horarioDao().listarPorMedicamentoSync(medicamento.getId());
                for (Horario horario : horarios) {
                    try {
                        String[] partes = horario.getHorario().split(":");
                        Calendar proximo = (Calendar) agora.clone();
                        proximo.set(Calendar.HOUR_OF_DAY, Integer.parseInt(partes[0]));
                        proximo.set(Calendar.MINUTE, Integer.parseInt(partes[1]));
                        proximo.set(Calendar.SECOND, 0);
                        proximo.set(Calendar.MILLISECOND, 0);
                        if (proximo.getTimeInMillis() <= System.currentTimeMillis()) {
                            proximo.add(Calendar.DAY_OF_MONTH, 1);
                        }
                        if (medicamento.getDataFim() != null &&
                                proximo.getTimeInMillis() > medicamento.getDataFim()) continue;
                        agendar(context, medicamento, horario.getHorario(), proximo.getTimeInMillis());
                    } catch (Exception ignorado) { }
                }
            }
        });
    }

    static void agendar(Context context, Medicamento medicamento, String horario, long instante) {
        Intent intent = new Intent(context, LembreteReceiver.class);
        intent.putExtra("medicamento_id", medicamento.getId());
        intent.putExtra("nome", medicamento.getNome());
        intent.putExtra("dosagem", medicamento.getDosagem() == null ? "" : medicamento.getDosagem());
        intent.putExtra("forma", medicamento.getForma());
        intent.putExtra("quantidade", String.valueOf(medicamento.getQuantidadePorDose()));
        intent.putExtra("observacoes", medicamento.getObservacoes() == null ? "" : medicamento.getObservacoes());
        intent.putExtra("horario", horario);
        intent.putExtra("instante", instante);
        int requestCode = (medicamento.getId() + "|" + horario).hashCode();
        PendingIntent pending = PendingIntent.getBroadcast(context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager alarm = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarm != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarm.canScheduleExactAlarms()) {
                    alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, instante, pending);
                } else {
                    alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, instante, pending);
                }
            } else {
                alarm.set(AlarmManager.RTC_WAKEUP, instante, pending);
            }
        }
    }

    /**
     * Cancela os alarmes antigos de um medicamento antes de editar ou excluir.
     * Os PendingIntents são identificados pelo ID do medicamento e pelo horário.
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
        int quantidade = 24 / intervalo;

        AlarmManager alarm = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarm == null) {
            return;
        }

        for (int indice = 0; indice < quantidade; indice++) {
            int total = (minutosIniciais + indice * intervalo * 60) % 1440;
            String horario = String.format(
                    java.util.Locale.getDefault(), "%02d:%02d", total / 60, total % 60
            );
            int requestCode = (medicamento.getId() + "|" + horario).hashCode();

            Intent intent = new Intent(context, LembreteReceiver.class);
            PendingIntent pending = PendingIntent.getBroadcast(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE
            );

            if (pending != null) {
                alarm.cancel(pending);
                pending.cancel();
            }
        }
    }

    private static long inicioDia(Calendar c) {
        Calendar dia = (Calendar) c.clone();
        dia.set(Calendar.HOUR_OF_DAY, 0);
        dia.set(Calendar.MINUTE, 0);
        dia.set(Calendar.SECOND, 0);
        dia.set(Calendar.MILLISECOND, 0);
        return dia.getTimeInMillis();
    }
}