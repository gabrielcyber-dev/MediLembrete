package com.example.medilembrete;

import android.content.Context;

import com.example.medilembrete.data.entity.Medicamento;

/** Agenda a próxima ocorrência regular depois do disparo de um lembrete. */
final class AgendadorNotificacaoProxima {
    private AgendadorNotificacaoProxima() {
    }

    static void reagendar(Context context, Medicamento medicamento, String horario) {
        AgendadorNotificacoes.agendarProximaOcorrencia(
                context, medicamento, horario, System.currentTimeMillis());
    }
}
