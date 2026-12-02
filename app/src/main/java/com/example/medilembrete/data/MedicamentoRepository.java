package com.example.medilembrete.data;

import androidx.annotation.NonNull;

import com.example.medilembrete.data.entity.Horario;
import com.example.medilembrete.data.entity.Medicamento;

import java.util.List;

/**
 * Coordena operações de medicamentos que envolvem mais de uma tabela.
 *
 * A Activity não precisa conhecer a sequência de inserts/updates: ela chama
 * o repositório, que mantém medicamento e horários consistentes em transação.
 */
public class MedicamentoRepository {

    public interface Callback {
        void aoConcluir(long medicamentoId);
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

        AppDatabase.executor.execute(() -> {
            final long[] novoId = new long[1];

            // O medicamento e seus horários são gravados juntos: ou tudo salva, ou nada salva.
            database.runInTransaction(() -> {
                novoId[0] = database.medicamentoDao().inserir(medicamento);

                for (String horario : horarios) {
                    database.horarioDao().inserir(new Horario(novoId[0], horario));
                }
            });

            if (callback != null) {
                callback.aoConcluir(novoId[0]);
            }
        });
    }

    public void atualizar(
            @NonNull Medicamento medicamento,
            @NonNull List<String> horarios,
            Callback callback
    ) {
        validar(medicamento, horarios);

        if (medicamento.getId() <= 0) {
            throw new IllegalArgumentException("Medicamento inválido para edição.");
        }

        AppDatabase.executor.execute(() -> {
            // Substitui os horários na mesma transação para evitar dados parciais.
            database.runInTransaction(() -> {
                database.medicamentoDao().atualizar(medicamento);
                database.horarioDao().excluirTodosDoMedicamento(medicamento.getId());

                for (String horario : horarios) {
                    database.horarioDao().inserir(
                            new Horario(medicamento.getId(), horario)
                    );
                }
            });

            if (callback != null) {
                callback.aoConcluir(medicamento.getId());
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
    }
}