package com.example.medilembrete;

import android.content.Context;

import com.example.medilembrete.data.entity.Medicamento;

/** Reagenda a ocorrência diária mesmo se o disparo anterior chegou com atraso. */
final class AgendadorNotificacaoProxima {

    private AgendadorNotificacaoProxima() {
    }

    static void reagendar(Context context, Medicamento medicamento, String horario, long instante) {
        AgendadorNotificacoes.agendarProximaOcorrencia(
                context, medicamento, horario, Math.max(instante, System.currentTimeMillis()));
    }
}
