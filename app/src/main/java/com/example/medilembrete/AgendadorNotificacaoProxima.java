package com.example.medilembrete;

import android.content.Context;
import android.content.Intent;
import android.util.Log;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.entity.Medicamento;

import java.util.Calendar;

/** Agenda a próxima ocorrência diária depois que um lembrete é disparado. */
final class AgendadorNotificacaoProxima {

    private static final String TAG = "AgendadorProxima";

    private AgendadorNotificacaoProxima() {
        // Classe utilitária: não deve ser instanciada.
    }

    static void reagendar(Context context, Intent lembreteAtual) {
        long medicamentoId = lembreteAtual.getLongExtra("medicamento_id", -1);
        String horario = lembreteAtual.getStringExtra("horario");

        if (medicamentoId < 0 || horario == null || horario.trim().isEmpty()) {
            return;
        }

        Context contextoSeguro = context.getApplicationContext();
        AppDatabase.executor.execute(() -> {
            Medicamento medicamento = AppDatabase.getInstance(contextoSeguro)
                    .medicamentoDao()
                    .buscarPorIdSync(medicamentoId);

            // O medicamento pode ter sido excluído enquanto o aviso estava ativo.
            if (medicamento == null) {
                return;
            }

            try {
                String[] partes = horario.split(":");
                Calendar proximo = Calendar.getInstance();
                proximo.set(Calendar.HOUR_OF_DAY, Integer.parseInt(partes[0]));
                proximo.set(Calendar.MINUTE, Integer.parseInt(partes[1]));
                proximo.set(Calendar.SECOND, 0);
                proximo.set(Calendar.MILLISECOND, 0);
                proximo.add(Calendar.DAY_OF_MONTH, 1);

                Long dataFim = medicamento.getDataFim();
                if (dataFim != null && proximo.getTimeInMillis() > dataFim) {
                    return;
                }

                // Reutiliza o mesmo método para manter extras e permissões consistentes.
                AgendadorNotificacoes.agendar(
                        contextoSeguro,
                        medicamento,
                        horario,
                        proximo.getTimeInMillis()
                );
            } catch (NumberFormatException | IndexOutOfBoundsException erro) {
                Log.w(TAG, "Não foi possível reagendar o horário " + horario, erro);
            }
        });
    }
}