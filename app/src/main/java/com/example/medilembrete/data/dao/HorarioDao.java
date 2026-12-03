package com.example.medilembrete.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.example.medilembrete.data.entity.Horario;

import java.util.List;

/** Operações sobre os horários vinculados a cada medicamento. */
@Dao
public interface HorarioDao {

    @Insert
    long inserir(Horario horario);

    @Update
    void atualizar(Horario horario);

    @Delete
    void excluir(Horario horario);

    @Query("SELECT * FROM horarios "
            + "WHERE medicamento_id = :medicamentoId ORDER BY horario ASC")
    LiveData<List<Horario>> listarPorMedicamento(long medicamentoId);

    /** Consulta síncrona para o agendador, executada em uma thread de trabalho. */
    @Query("SELECT * FROM horarios "
            + "WHERE medicamento_id = :medicamentoId ORDER BY horario ASC")
    List<Horario> listarPorMedicamentoSync(long medicamentoId);

    @Query("DELETE FROM horarios WHERE medicamento_id = :medicamentoId")
    void excluirTodosDoMedicamento(long medicamentoId);

    @Query("SELECT EXISTS(SELECT 1 FROM horarios WHERE medicamento_id = :id AND horario = :horario)")
    boolean contemHorario(long id, String horario);

    @Query("SELECT * FROM horarios ORDER BY horario ASC")
    LiveData<List<Horario>> observarTodos();
}