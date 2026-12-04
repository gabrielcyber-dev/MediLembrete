package com.example.medilembrete.data;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.WorkerThread;

import com.example.medilembrete.data.entity.Horario;
import com.example.medilembrete.data.entity.Medicamento;
import com.example.medilembrete.data.entity.RegistroDose;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Coordena operações de medicamentos que envolvem mais de uma tabela.
 *
 * A Activity não precisa conhecer a sequência de inserts/updates: ela chama
 * o repositório, que mantém medicamento e horários consistentes em transação.
 */
public class MedicamentoRepository {

    public interface Callback {
        void aoConcluir(long medicamentoId);

        default void aoFalhar(RuntimeException erro) {
        }
    }

    private final AppDatabase database;

    public MedicamentoRepository(@NonNull AppDatabase database) {
        this.database = database;
    }

    public void cadastrar(
            @NonNull Medicamento medicamento,
            @NonNull List<String> horarios,
            Callback callback
    ) {
        validar(medicamento, horarios);
        Set<String> agenda = new LinkedHashSet<>(horarios);
        executar(() -> database.runInTransaction(() -> {
            long id = database.medicamentoDao().inserir(medicamento);
            inserirHorarios(id, agenda);
            return id;
        }), callback);
    }

    public void atualizar(
            @NonNull Medicamento medicamento,
            @NonNull List<String> horarios,
            Callback callback
    ) {
        validar(medicamento, horarios);
        long id = medicamento.getId();
        if (id <= 0) {
            throw new IllegalArgumentException("Medicamento inválido para edição.");
        }

        Set<String> agenda = new LinkedHashSet<>(horarios);
        executar(() -> database.runInTransaction(() -> {
            if (database.medicamentoDao().atualizar(medicamento) == 0) {
                throw new IllegalStateException("Medicamento não encontrado.");
            }
            database.horarioDao().excluirTodosDoMedicamento(id);
            inserirHorarios(id, agenda);

            // Preserva doses concluídas e as pendentes que continuam na agenda.
            database.registroDoseDao().excluirPendentesForaDoTratamento(id,
                    medicamento.getDataInicio(), medicamento.getDataFim());
            List<String> horariosValidos = new ArrayList<>(agenda);
            for (RegistroDose dose
                    : database.registroDoseDao().pendentesDoMedicamento(id)) {
                long instante = dose.getDataHoraProgramada();
                if (!GeradorDeDoses.instantesDoDia(instante, horariosValidos).contains(instante)) {
                    database.registroDoseDao().excluirPendente(dose.getId());
                }
            }
            return id;
        }), callback);
    }

    private void inserirHorarios(long medicamentoId, Set<String> horarios) {
        for (String horario : horarios) {
            database.horarioDao().inserir(new Horario(medicamentoId, horario));
        }
    }

    private interface Gravacao {
        @WorkerThread
        long executar();
    }

    private void executar(Gravacao gravacao, Callback callback) {
        AppDatabase.executor.execute(() -> {
            long id;
            try {
                id = gravacao.executar();
            } catch (RuntimeException erro) {
                Log.e("MedicamentoRepository", "Falha na gravação", erro);
                if (callback != null) {
                    callback.aoFalhar(erro);
                }
                return;
            }
            if (callback != null) {
                callback.aoConcluir(id);
            }
        });
    }

    private void validar(Medicamento medicamento, List<String> horarios) {
        MedicamentoValidator.validar(
                medicamento.getNome(),
                medicamento.getQuantidadePorDose(),
                medicamento.getDataInicio(),
                medicamento.getDataFim()
        );

        if (horarios == null || horarios.isEmpty()) {
            throw new IllegalArgumentException("Selecione um horário inicial.");
        }
        GeradorDeDoses.instantesDoDia(medicamento.getDataInicio(), horarios);
    }
}