package com.example.medilembrete;

import android.content.Context;

import com.example.medilembrete.data.entity.Medicamento;

import java.util.Calendar;

/** Agenda a próxima ocorrência diária depois que um lembrete é disparado. */
final class AgendadorNotificacaoProxima {

    private AgendadorNotificacaoProxima() {
    }

    /** Chamado no executor de alarmes, antes de concluir o broadcast. */
    static void reagendar(Context context, Medicamento medicamento, String horario) {
        AgendadorNotificacoes.agendarProximaOcorrencia(
                context, medicamento, horario, Calendar.getInstance());
    }
}
