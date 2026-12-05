package com.example.medilembrete.data;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.example.medilembrete.data.dao.HorarioDao;
import com.example.medilembrete.data.dao.MedicamentoDao;
import com.example.medilembrete.data.dao.RegistroDoseDao;
import com.example.medilembrete.data.entity.Horario;
import com.example.medilembrete.data.entity.Medicamento;
import com.example.medilembrete.data.entity.RegistroDose;
import com.example.medilembrete.data.entity.StatusDose;

import java.util.ArrayList;
import java.util.List;

/** Gera a agenda a partir dos horários cadastrados e atualiza o histórico das doses. */
public class RegistroDoseRepository {

    /** Chamado numa thread de background - use runOnUiThread para mexer na UI. */
    public interface Callback<T> {
        void aoConcluir(T resultado);
    }

    private static final String TAG = "RegistroDoseRepository";

    private final MedicamentoDao medicamentoDao;
    private final HorarioDao horarioDao;
    private final RegistroDoseDao registroDoseDao;

    public RegistroDoseRepository(@NonNull AppDatabase db) {
        this.medicamentoDao = db.medicamentoDao();
        this.horarioDao = db.horarioDao();
        this.registroDoseDao = db.registroDoseDao();
    }

    /** Doses programadas para o dia do instante informado, da mais cedo para a mais tarde. */
    public LiveData<List<RegistroDose>> dosesDoDia(long dia) {
        return registroDoseDao.listarPorPeriodo(
                GeradorDeDoses.inicioDoDia(dia), GeradorDeDoses.inicioDoDiaSeguinte(dia));
    }

    /** Quantas doses do dia já foram tomadas. */
    public LiveData<Integer> tomadasNoDia(long dia) {
        return contarNoDia(StatusDose.TOMADO, dia);
    }

    /** Quantas doses do dia continuam pendentes. */
    public LiveData<Integer> pendentesNoDia(long dia) {
        return contarNoDia(StatusDose.PENDENTE, dia);
    }

    /** Quantas doses do dia ficaram sem ser tomadas. */
    public LiveData<Integer> perdidasNoDia(long dia) {
        return contarNoDia(StatusDose.PERDIDO, dia);
    }

    private LiveData<Integer> contarNoDia(StatusDose status, long dia) {
        return registroDoseDao.contarPorStatusNoPeriodo(status,
                GeradorDeDoses.inicioDoDia(dia), GeradorDeDoses.inicioDoDiaSeguinte(dia));
    }

    /** Próxima dose ainda pendente a partir do instante informado, ou nulo se não houver. */
    public LiveData<RegistroDose> proximaDose(long agora) {
        return registroDoseDao.proximaDosePendente(agora);
    }

    /** Histórico completo, da dose mais recente para a mais antiga. */
    public LiveData<List<RegistroDose>> historico() {
        return registroDoseDao.historicoCompleto();
    }

    /** Histórico de um medicamento só. */
    public LiveData<List<RegistroDose>> historicoDoMedicamento(long medicamentoId) {
        return registroDoseDao.historicoPorMedicamento(medicamentoId);
    }

    /**
     * Cria as doses pendentes do dia para todos os medicamentos em tratamento,
     * combinando cada horário cadastrado com a data do dia.
     *
     * É seguro chamar quantas vezes quiser (ao abrir o app, por exemplo): uma
     * dose já existente é ignorada, e o status de quem já tomou não se perde.
     *
     * @param callback recebe quantas doses foram criadas nesta chamada
     */
    public void gerarDosesDoDia(long dia, Callback<Integer> callback) {
        executar(() -> {
            long inicioDoDia = GeradorDeDoses.inicioDoDia(dia);
            long fimDoDia = GeradorDeDoses.inicioDoDiaSeguinte(dia);
            int criadas = 0;

            for (Medicamento medicamento : medicamentoDao.listarAtivosNoPeriodoSync(inicioDoDia, fimDoDia)) {
                for (long instante : instantesValidosDoDia(medicamento.getId(), inicioDoDia)) {
                    if (!GeradorDeDoses.tratamentoAtivoEm(
                            medicamento.getDataInicio(), medicamento.getDataFim(), instante)) {
                        continue;
                    }

                    long id = registroDoseDao.inserirSeNaoExistir(new RegistroDose(
                            medicamento.getId(), instante, null, StatusDose.PENDENTE));
                    if (id != -1) {
                        criadas++;
                    }
                }
            }

            if (callback != null) {
                callback.aoConcluir(criadas);
            }
        });
    }

    /**
     * Horários do medicamento convertidos nos instantes daquele dia. Um horário
     * antigo inválido é ignorado para preservar a geração das demais doses.
     */
    private List<Long> instantesValidosDoDia(long medicamentoId, long inicioDoDia) {
        List<String> horarios = new ArrayList<>();
        for (Horario horario : horarioDao.listarPorMedicamentoSync(medicamentoId)) {
            horarios.add(horario.getHorario());
        }

        List<Long> instantes = new ArrayList<>();
        for (String horario : horarios) {
            try {
                instantes.add(GeradorDeDoses.instanteDaDose(inicioDoDia, horario));
            } catch (IllegalArgumentException horarioInvalido) {
                Log.w(TAG, "Horário inválido ignorado: " + horario);
            }
        }
        return instantes;
    }

    /**
     * Registra a dose como tomada, guardando o instante do registro.
     * Uma dose perdida pode ser marcada como tomada depois - tomar atrasado
     * ainda conta -, mas uma dose já tomada não tem a hora regravada.
     *
     * @param callback recebe true se a dose mudou de status nesta chamada
     */
    public void marcarComoTomada(long registroId, long dataHoraRegistro, Callback<Boolean> callback) {
        executar(() -> {
            boolean alterada;
            try {
                alterada = registroDoseDao.marcarComoTomada(registroId, dataHoraRegistro) > 0;
            } catch (RuntimeException erro) {
                Log.e(TAG, "Falha ao confirmar dose", erro);
                alterada = false;
            }
            if (callback != null) {
                callback.aoConcluir(alterada);
            }
        });
    }

    /**
     * Marca como perdidas as doses pendentes cujo horário já passou do limite.
     * Serve para o app não mostrar como "pendente" uma dose de ontem.
     *
     * @param callback recebe quantas doses passaram para PERDIDO
     */
    public void marcarAtrasadasComoPerdidas(long limite, Callback<Integer> callback) {
        executar(() -> {
            int alteradas = registroDoseDao.marcarPendentesAtrasadasComoPerdidas(limite);
            if (callback != null) {
                callback.aoConcluir(alteradas);
            }
        });
    }

    private void executar(Runnable operacao) {
        AppDatabase.executor.execute(() -> {
            try {
                operacao.run();
            } catch (RuntimeException erro) {
                Log.e(TAG, "Falha ao atualizar doses", erro);
            }
        });
    }
}
