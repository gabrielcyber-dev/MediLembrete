package com.example.medilembrete;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.IBinder;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** Mantém som e vibração enquanto houver lembretes ativos. Chamadas na thread principal. */
public final class AlarmeService extends Service {
    private static final String CANAL = "alarme_em_execucao";
    private static final int NOTIFICACAO_SERVICO = 839314;
    private static final Map<Integer, Boolean> avisos = new HashMap<>();
    private static AlarmeService ativo;

    private MediaPlayer som;
    private Vibrator vibrador;
    private boolean vibrando;

    static void iniciar(Context context, int id) {
        avisos.put(id, true);
        try {
            ContextCompat.startForegroundService(context, new Intent(context, AlarmeService.class));
        } catch (IllegalStateException | SecurityException erro) {
            avisos.remove(id);
            Log.w("AlarmeService", "O Android restringiu a execução do alarme em segundo plano.", erro);
        }
    }

    static void silenciar(int id) {
        if (avisos.containsKey(id)) {
            avisos.put(id, false);
            if (ativo != null) {
                ativo.atualizarSaidas();
            }
        }
    }

    static void encerrar(int id) {
        avisos.remove(id);
        if (ativo != null) {
            ativo.atualizarSaidas();
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        ativo = this;
        vibrador = getSystemService(Vibrator.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager.class).createNotificationChannel(
                    new NotificationChannel(CANAL, "Alarme em execução", NotificationManager.IMPORTANCE_LOW));
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        startForeground(NOTIFICACAO_SERVICO, new NotificationCompat.Builder(this, CANAL)
                .setSmallIcon(R.drawable.ic_clock)
                .setContentTitle("Alarme de medicamento ativo")
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setOngoing(true)
                .build());
        atualizarSaidas();
        return START_NOT_STICKY;
    }

    private void atualizarSaidas() {
        boolean temAvisos = !avisos.isEmpty();
        if (avisos.containsValue(true)) {
            if (som == null) {
                iniciarSom();
            }
        } else {
            pararSom();
        }

        if (temAvisos && !vibrando && vibrador != null && vibrador.hasVibrator()) {
            long[] padrao = {0, 900, 450, 900, 450};
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrador.vibrate(VibrationEffect.createWaveform(padrao, 0), atributosDoAlarme());
            } else {
                vibrador.vibrate(padrao, 0, atributosDoAlarme());
            }
            vibrando = true;
        }

        if (!temAvisos) {
            pararVibracao();
            stopSelf();
        }
    }

    private AudioAttributes atributosDoAlarme() {
        return new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    }

    private void iniciarSom() {
        MediaPlayer player = new MediaPlayer();
        try {
            player.setAudioAttributes(atributosDoAlarme());
            player.setDataSource(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM));
            player.setLooping(true);
            player.setOnPreparedListener(preparado -> {
                if (som == preparado) {
                    preparado.start();
                }
            });
            player.setOnErrorListener((falhou, tipo, extra) -> {
                if (som == falhou) {
                    pararSom();
                }
                return true;
            });
            som = player;
            player.prepareAsync();
        } catch (IOException | RuntimeException erro) {
            som = null;
            player.release();
            Log.w("AlarmeService", "Não foi possível reproduzir o toque configurado.", erro);
        }
    }

    private void pararSom() {
        if (som != null) {
            som.release();
            som = null;
        }
    }

    private void pararVibracao() {
        if (vibrando) {
            vibrador.cancel();
            vibrando = false;
        }
    }

    @Override
    public void onDestroy() {
        ativo = null;
        pararSom();
        pararVibracao();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
