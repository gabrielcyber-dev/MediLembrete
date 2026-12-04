package com.example.medilembrete.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;

import com.example.medilembrete.data.entity.RegistroDose;
import com.example.medilembrete.data.entity.StatusDose;

import java.util.List;

/** Consultas e atualizações do histórico de doses. */
@Dao
public interface RegistroDoseDao {

    @Insert
    long inserir(RegistroDose registro);

    /**
     * Evita criar duas doses para o mesmo medicamento e instante programado.
     * A consulta e a inserção acontecem na mesma transação.
     *
     * @return ID do novo registro ou -1 quando a dose já existe.
     */
    @Transaction
    default long inserirSeNaoExistir(RegistroDose registro) {
        boolean jaExiste = existeDoseNoInstante(
                registro.getMedicamentoId(),
                registro.getDataHoraProgramada()
        );

        return jaExiste ? -1 : inserir(registro);
    }

    @Query("SELECT * FROM registros_dose "
            + "WHERE medicamento_id = :medicamentoId "
            + "AND data_hora_programada = :instante LIMIT 1")
    RegistroDose buscarDoseNoInstante(long medicamentoId, long instante);

    /**
     * Confirma a dose mesmo se ela ainda não tiver sido criada pela geração diária.
     * A transação evita perder a confirmação por uma disputa entre tarefas em background.
     */
    @Transaction
    default void registrarDoseComoTomada(
            long medicamentoId,
            long instante,
            long registradoEm
    ) {
        RegistroDose dose = buscarDoseNoInstante(medicamentoId, instante);

        if (dose == null) {
            inserir(new RegistroDose(
                    medicamentoId, instante, registradoEm, StatusDose.TOMADO
            ));
            return;
        }

        marcarDoseDoAlarmeComoTomada(medicamentoId, instante, registradoEm);
    }

    @Query("SELECT EXISTS(SELECT 1 FROM registros_dose "
            + "WHERE medicamento_id = :medicamentoId "
            + "AND data_hora_programada = :instante)")
    boolean existeDoseNoInstante(long medicamentoId, long instante);

    @Update
    void atualizar(RegistroDose registro);

    @Query("SELECT * FROM registros_dose WHERE medicamento_id = :medicamentoId "
            + "ORDER BY data_hora_programada DESC")
    LiveData<List<RegistroDose>> historicoPorMedicamento(long medicamentoId);

    @Query("SELECT * FROM registros_dose ORDER BY data_hora_programada DESC")
    LiveData<List<RegistroDose>> historicoCompleto();

    @Query("SELECT * FROM registros_dose "
            + "WHERE data_hora_programada >= :inicio "
            + "AND data_hora_programada < :fim "
            + "ORDER BY data_hora_programada ASC")
    LiveData<List<RegistroDose>> listarPorPeriodo(long inicio, long fim);

    @Query("SELECT COUNT(*) FROM registros_dose "
            + "WHERE status = :status "
            + "AND data_hora_programada >= :inicio "
            + "AND data_hora_programada < :fim")
    LiveData<Integer> contarPorStatusNoPeriodo(
            StatusDose status,
            long inicio,
            long fim
    );

    @Query("SELECT * FROM registros_dose "
            + "WHERE status = 'PENDENTE' "
            + "AND data_hora_programada >= :agora "
            + "ORDER BY data_hora_programada ASC LIMIT 1")
    LiveData<RegistroDose> proximaDosePendente(long agora);

    @Query("SELECT * FROM registros_dose "
            + "WHERE status = 'PENDENTE' "
            + "AND data_hora_programada < :limite "
            + "ORDER BY data_hora_programada ASC")
    List<RegistroDose> pendentesAtrasadas(long limite);

    /** Remove somente doses pendentes de um medicamento ao alterar sua agenda. */
    @Query("DELETE FROM registros_dose WHERE medicamento_id = :medicamentoId AND status = 'PENDENTE'")
    int excluirPendentesDoMedicamento(long medicamentoId);

    @Query("DELETE FROM registros_dose WHERE medicamento_id = :medicamentoId AND status = 'PENDENTE' "
            + "AND (data_hora_programada < :inicio OR (:fim IS NOT NULL AND data_hora_programada > :fim))")
    void excluirPendentesForaDoTratamento(long medicamentoId, long inicio, Long fim);

    @Query("SELECT * FROM registros_dose WHERE medicamento_id = :medicamentoId AND status = 'PENDENTE'")
    List<RegistroDose> pendentesDoMedicamento(long medicamentoId);

    @Query("DELETE FROM registros_dose WHERE id = :id AND status = 'PENDENTE'")
    void excluirPendente(long id);

    /** Marca uma dose específica como tomada sem sobrescrever uma já confirmada. */
    @Query("UPDATE registros_dose "
            + "SET status = 'TOMADO', data_hora_registro = :dataHoraRegistro "
            + "WHERE id = :registroId AND status != 'TOMADO'")
    int marcarComoTomada(long registroId, long dataHoraRegistro);

    /** Marca como perdida a dose cuja notificação foi explicitamente dispensada. */
    @Transaction
    default void registrarDoseComoPerdida(long medicamentoId, long instante) {
        RegistroDose dose = buscarDoseNoInstante(medicamentoId, instante);
        if (dose == null) {
            inserir(new RegistroDose(medicamentoId, instante, null, StatusDose.PERDIDO));
        } else {
            marcarDoseDoAlarmeComoPerdida(medicamentoId, instante);
        }
    }

    /** Confirma a dose acionada pelo alarme usando medicamento e instante programado. */
    @Query("UPDATE registros_dose "
            + "SET status = 'TOMADO', data_hora_registro = :registradoEm "
            + "WHERE medicamento_id = :medicamentoId "
            + "AND data_hora_programada = :instante "
            + "AND status != 'TOMADO'")
    int marcarDoseDoAlarmeComoTomada(
            long medicamentoId,
            long instante,
            long registradoEm
    );

    /** Marca como perdida uma dose pendente dispensada na central de notificações. */
    @Query("UPDATE registros_dose SET status = 'PERDIDO' "
            + "WHERE medicamento_id = :medicamentoId "
            + "AND data_hora_programada = :instante "
            + "AND status = 'PENDENTE'")
    int marcarDoseDoAlarmeComoPerdida(long medicamentoId, long instante);

    /** Marca como perdidas as doses pendentes cujo horário já passou. */
    @Query("UPDATE registros_dose SET status = 'PERDIDO' "
            + "WHERE status = 'PENDENTE' AND data_hora_programada < :limite")
    int marcarPendentesAtrasadasComoPerdidas(long limite);
}