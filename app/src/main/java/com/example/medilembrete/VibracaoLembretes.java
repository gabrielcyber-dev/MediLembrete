package com.example.medilembrete;

import android.app.NotificationManager;
import android.content.Context;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.util.Log;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/** Mantém a vibração de alarme separada do toque da notificação. */
final class VibracaoLembretes {

    private static final long INTERVALO_REVISAO_MS = 3_000;
    private static final Set<String> AVISOS_ATIVOS = new HashSet<>();
    private static final Handler PRINCIPAL = new Handler(Looper.getMainLooper());
    private static final Runnable REVISAO = VibracaoLembretes::revisarAvisosAtivos;

    private static NotificationManager notificacoes;
    private static Vibrator vibrador;

    private VibracaoLembretes() {
    }

    static synchronized void iniciar(Context context, String chave) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (!NotificacaoUtils.canalPermiteVibracao(manager) || AVISOS_ATIVOS.contains(chave)) {
            return;
        }
        Vibrator dispositivo = obterVibrador(context);
        if (dispositivo == null || !dispositivo.hasVibrator()) {
            return;
        }
        try {
            vibrar(dispositivo);
        } catch (RuntimeException erro) {
            Log.w("VibracaoLembretes", "Vibração de alarme indisponível", erro);
            return;
        }
        if (AVISOS_ATIVOS.isEmpty()) {
            notificacoes = manager;
            vibrador = dispositivo;
            PRINCIPAL.postDelayed(REVISAO, INTERVALO_REVISAO_MS);
        }
        AVISOS_ATIVOS.add(chave);
    }

    static synchronized void encerrar(String chave) {
        if (AVISOS_ATIVOS.remove(chave) && AVISOS_ATIVOS.isEmpty()) {
            cancelarVibracao();
        }
    }

    private static synchronized void revisarAvisosAtivos() {
        if (AVISOS_ATIVOS.isEmpty()) {
            return;
        }
        // O sistema também pode remover avisos ao desativar um canal, sem enviar deleteIntent.
        Iterator<String> chaves = AVISOS_ATIVOS.iterator();
        while (chaves.hasNext()) {
            if (!NotificacaoUtils.avisoAtivo(notificacoes, chaves.next())) {
                chaves.remove();
            }
        }
        if (AVISOS_ATIVOS.isEmpty() || !NotificacaoUtils.canalPermiteVibracao(notificacoes)) {
            AVISOS_ATIVOS.clear();
            cancelarVibracao();
        } else {
            PRINCIPAL.postDelayed(REVISAO, INTERVALO_REVISAO_MS);
        }
    }

    private static void cancelarVibracao() {
        PRINCIPAL.removeCallbacks(REVISAO);
        vibrador.cancel();
        vibrador = null;
        notificacoes = null;
    }

    @SuppressWarnings("deprecation") // As versões anteriores ao Android 13 usam AudioAttributes.
    private static void vibrar(Vibrator dispositivo) {
        long[] padrao = NotificacaoUtils.PADRAO_VIBRACAO;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            dispositivo.vibrate(VibrationEffect.createWaveform(padrao, 0),
                    VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM));
        } else {
            AudioAttributes atributos = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                dispositivo.vibrate(VibrationEffect.createWaveform(padrao, 0), atributos);
            } else {
                dispositivo.vibrate(padrao, 0, atributos);
            }
        }
    }

    private static Vibrator obterVibrador(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibratorManager manager = context.getSystemService(VibratorManager.class);
            return manager == null ? null : manager.getDefaultVibrator();
        }
        return context.getSystemService(Vibrator.class);
    }
}
