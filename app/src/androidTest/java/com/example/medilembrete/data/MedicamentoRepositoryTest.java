package com.example.medilembrete.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.arch.core.executor.testing.InstantTaskExecutorRule;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.medilembrete.LiveDataTestUtil;
import com.example.medilembrete.data.entity.Medicamento;
import com.example.medilembrete.data.entity.RegistroDose;
import com.example.medilembrete.data.entity.StatusDose;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

@RunWith(AndroidJUnit4.class)
public class MedicamentoRepositoryTest {

    @Rule
    public InstantTaskExecutorRule instantExecutorRule = new InstantTaskExecutorRule();

    private AppDatabase db;
    private MedicamentoRepository repository;

    @Before
    public void criarBancoEmMemoria() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        repository = new MedicamentoRepository(db);
    }

    @After
    public void fecharBanco() {
        db.close();
    }

    @Test
    public void cadastrar_gravaMedicamentoEChamaCallbackComOId() throws InterruptedException {
        Medicamento medicamento = new Medicamento("Losartana", "50 mg", 1,
                1_700_000_000_000L, null, null);

        CountDownLatch latch = new CountDownLatch(1);
        AtomicLong idGerado = new AtomicLong(-1);

        repository.cadastrar(medicamento, Collections.singletonList("08:00"), id -> {
            idGerado.set(id);
            latch.countDown();
        });

        assertTrue("callback não foi chamado a tempo", latch.await(2, TimeUnit.SECONDS));

        Medicamento salvo = LiveDataTestUtil.getOrAwaitValue(
                db.medicamentoDao().buscarPorId(idGerado.get()));

        assertEquals("Losartana", salvo.getNome());
        assertNull(salvo.getDataFim());
    }

    @Test
    public void atualizar_removePendentesObsoletasEPreservaDosesConfirmadas() throws Exception {
        long ontem = GeradorDeDoses.inicioDoDia(System.currentTimeMillis()) - 1;
        long horarioMantido = GeradorDeDoses.instanteDaDose(ontem, "08:00");
        long horarioRemovido = GeradorDeDoses.instanteDaDose(ontem, "14:00");
        long horarioConfirmado = GeradorDeDoses.instanteDaDose(ontem, "20:00");
        Medicamento medicamento = new Medicamento("Teste", null, 1,
                GeradorDeDoses.inicioDoDia(ontem), null, null);
        long id = db.medicamentoDao().inserir(medicamento);
        medicamento.setId(id);
        db.registroDoseDao().inserir(new RegistroDose(id, horarioMantido, null, StatusDose.PENDENTE));
        db.registroDoseDao().inserir(new RegistroDose(id, horarioRemovido, null, StatusDose.PENDENTE));
        db.registroDoseDao().inserir(new RegistroDose(
                id, horarioConfirmado, horarioConfirmado, StatusDose.TOMADO));

        CountDownLatch latch = new CountDownLatch(1);
        repository.atualizar(medicamento, Arrays.asList("08:00", "16:00"), ignorado -> latch.countDown());

        assertTrue(latch.await(5, TimeUnit.SECONDS));
        assertNull(db.registroDoseDao().buscarDoseNoInstante(id, horarioRemovido));
        assertEquals(StatusDose.PENDENTE,
                db.registroDoseDao().buscarDoseNoInstante(id, horarioMantido).getStatus());
        assertEquals(StatusDose.TOMADO,
                db.registroDoseDao().buscarDoseNoInstante(id, horarioConfirmado).getStatus());
    }

    @Test(expected = IllegalArgumentException.class)
    public void cadastrar_nomeVazio_lancaExcecaoAntesDeGravar() {
        Medicamento invalido = new Medicamento("", "50 mg", 1, 1_700_000_000_000L, null, null);
        repository.cadastrar(invalido, Collections.singletonList("08:00"), id -> { });
    }
}
