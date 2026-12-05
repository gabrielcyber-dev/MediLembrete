package com.example.medilembrete;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

public class NotificacaoUtilsTest {

    @Test
    public void chaveSeparaDosesDoMesmoMedicamentoEmDiasDiferentes() {
        assertNotEquals(NotificacaoUtils.chaveDaDose(7, 1_800_000_000_000L),
                NotificacaoUtils.chaveDaDose(7, 1_800_086_400_000L));
    }

    @Test
    public void chaveMantemOsLimitesDoIdEDoInstante() {
        assertEquals("dose:7:123", NotificacaoUtils.chaveDaDose(7, 123));
        assertNotEquals(NotificacaoUtils.chaveDaDose(7, 123),
                NotificacaoUtils.chaveDaDose(71, 23));
    }
}
