package com.example.medilembrete.data;

import android.content.Context;
import android.database.Cursor;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.example.medilembrete.data.dao.HorarioDao;
import com.example.medilembrete.data.dao.MedicamentoDao;
import com.example.medilembrete.data.dao.RegistroDoseDao;
import com.example.medilembrete.data.entity.Horario;
import com.example.medilembrete.data.entity.Medicamento;
import com.example.medilembrete.data.entity.RegistroDose;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Ponto central de acesso ao banco Room do aplicativo.
 *
 * A instância é compartilhada pelo processo e as operações de escrita/leitura
 * síncrona devem ser executadas pelo executor, nunca na thread principal.
 */
@Database(
        entities = {
                Medicamento.class,
                Horario.class,
                RegistroDose.class
        },
        version = 4,
        exportSchema = false
)
@TypeConverters(Converters.class)
public abstract class AppDatabase extends RoomDatabase {

    private static final String NOME_BANCO = "medilembrete_db";
    private static final int QUANTIDADE_THREADS = 4;

    private static volatile AppDatabase instancia;

    /** Executor compartilhado para operações de banco fora da interface. */
    public static final ExecutorService executor =
            Executors.newFixedThreadPool(QUANTIDADE_THREADS);

    public abstract MedicamentoDao medicamentoDao();

    public abstract HorarioDao horarioDao();

    public abstract RegistroDoseDao registroDoseDao();

    /*
     * As versões 2 e 3 circularam com pequenas diferenças entre branches.
     * Antes de adicionar uma coluna, verificamos se ela já existe para evitar
     * perda de dados ou falha por "duplicate column" em instalações existentes.
     */
    private static void garantirColunasDaInterface(SupportSQLiteDatabase database) {
        adicionarColunaSeAusente(
                database,
                "forma",
                "ALTER TABLE medicamentos ADD COLUMN forma "
                        + "TEXT NOT NULL DEFAULT 'Comprimido'"
        );
        adicionarColunaSeAusente(
                database,
                "cor_identificacao",
                "ALTER TABLE medicamentos ADD COLUMN cor_identificacao "
                        + "TEXT NOT NULL DEFAULT '#FF3E00'"
        );
        adicionarColunaSeAusente(
                database,
                "horario_inicial",
                "ALTER TABLE medicamentos ADD COLUMN horario_inicial "
                        + "TEXT NOT NULL DEFAULT '08:00'"
        );
        adicionarColunaSeAusente(
                database,
                "intervalo_horas",
                "ALTER TABLE medicamentos ADD COLUMN intervalo_horas "
                        + "INTEGER NOT NULL DEFAULT 24"
        );
        adicionarColunaSeAusente(
                database,
                "duracao_dias",
                "ALTER TABLE medicamentos ADD COLUMN duracao_dias INTEGER"
        );
    }

    private static void adicionarColunaSeAusente(
            SupportSQLiteDatabase database,
            String nomeColuna,
            String comandoSql
    ) {
        boolean colunaExiste = false;

        try (Cursor cursor = database.query("PRAGMA table_info(medicamentos)")) {
            int indiceNome = cursor.getColumnIndexOrThrow("name");

            while (cursor.moveToNext()) {
                if (nomeColuna.equals(cursor.getString(indiceNome))) {
                    colunaExiste = true;
                    break;
                }
            }
        }

        if (!colunaExiste) {
            database.execSQL(comandoSql);
        }
    }

    static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            garantirColunasDaInterface(database);
        }
    };

    static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            garantirColunasDaInterface(database);
        }
    };

    /** Retorna a instância única do banco, criada com o contexto da aplicação. */
    public static AppDatabase getInstance(@NonNull Context context) {
        if (instancia == null) {
            synchronized (AppDatabase.class) {
                if (instancia == null) {
                    instancia = Room.databaseBuilder(
                            context.getApplicationContext(),
                            AppDatabase.class,
                            NOME_BANCO
                    )
                            .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                            .build();
                }
            }
        }

        return instancia;
    }
}