package com.example.medilembrete.data;

import androidx.annotation.NonNull;

import com.example.medilembrete.data.entity.Horario;
import com.example.medilembrete.data.entity.Medicamento;
import com.example.medilembrete.data.entity.RegistroDose;
import com.example.medilembrete.data.entity.StatusDose;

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
                atualizarDosesDeHoje(medicamento, novoId[0], horarios);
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
                removerPendentesObsoletas(database, medicamento, horarios);
                atualizarDosesDeHoje(medicamento, medicamento.getId(), horarios);
            });

            if (callback != null) {
                callback.aoConcluir(medicamento.getId());
            }
        });
    }

    static void removerPendentesObsoletas(
            AppDatabase database, Medicamento medicamento, List<String> horarios
    ) {
        for (RegistroDose dose : database.registroDoseDao()
                .pendentesDoMedicamento(medicamento.getId())) {
            long instante = dose.getDataHoraProgramada();
            if (!GeradorDeDoses.tratamentoAtivoEm(
                    medicamento.getDataInicio(), medicamento.getDataFim(), instante)
                    || !GeradorDeDoses.instantesDoDia(instante, horarios).contains(instante)) {
                database.registroDoseDao().excluirPendente(dose.getId());
            }
        }
    }

    private void atualizarDosesDeHoje(Medicamento medicamento, long id, List<String> horarios) {
        long agora = System.currentTimeMillis();
        for (long instante : GeradorDeDoses.instantesDoDia(agora, horarios)) {
            if (instante >= agora && GeradorDeDoses.tratamentoAtivoEm(
                    medicamento.getDataInicio(), medicamento.getDataFim(), instante)) {
                database.registroDoseDao().inserirSeNaoExistir(
                        new RegistroDose(id, instante, null, StatusDose.PENDENTE));
            }
        }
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