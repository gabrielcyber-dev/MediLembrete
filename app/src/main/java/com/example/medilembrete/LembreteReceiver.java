package com.example.medilembrete;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.media.AudioManager;
import android.media.RingtoneManager;
import android.net.Uri;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.GeradorDeDoses;
import com.example.medilembrete.data.dao.RegistroDoseDao;
import com.example.medilembrete.data.entity.Medicamento;
import com.example.medilembrete.data.entity.RegistroDose;
import com.example.medilembrete.data.entity.StatusDose;

/** Entrega os alarmes e coordena as ações associadas à mesma dose programada. */
public class LembreteReceiver extends BroadcastReceiver {

    static final String ACAO_DISPARO_ADIADO = "com.example.medilembrete.DISPARO_ADIADO";

    public static final String ACAO_TOMADO = "com.example.medilembrete.TOMADO";
    public static final String ACAO_ADIAR = "com.example.medilembrete.ADIAR";
    public static final String ACAO_DISPENSADO = "com.example.medilembrete.DISPENSADO";

    private static final String TAG = "MedLembreteAlarm";
    private static final long CINCO_MINUTOS_MS = 5 * 60 * 1000L;

    @Override
    public void onReceive(Context context, Intent intent) {
        final PendingResult resultado = goAsync();
        final Context app = context.getApplicationContext();
        AppDatabase.executor.execute(() -> {
            try {
                processar(app, intent);
            } catch (RuntimeException erro) {
                Log.e(TAG, "Falha no lembrete", erro);
            } finally {
                resultado.finish();
            }
        });
    }

    private void processar(Context context, Intent intent) {
        long medicamentoId = intent.getLongExtra("medicamento_id", -1);
        long instante = intent.getLongExtra("instante", -1);
        String horario = intent.getStringExtra("horario");
        if (medicamentoId <= 0 || instante < 0 || horario == null) {
            return;
        }

        AppDatabase database = AppDatabase.getInstance(context);
        RegistroDoseDao doses = database.registroDoseDao();
        String chave = NotificacaoUtils.chaveDaDose(medicamentoId, instante);
        String acao = intent.getAction();

        if (ACAO_DISPENSADO.equals(acao)) {
            NotificacaoUtils.encerrar(context, chave);
            doses.marcarDoseDoAlarmeComoPerdida(medicamentoId, instante);
            return;
        }
        if (ACAO_TOMADO.equals(acao)) {
            doses.marcarDoseDoAlarmeComoTomada(medicamentoId, instante, System.currentTimeMillis());
            cancelarAdiado(context, medicamentoId, horario);
            encerrarAlerta(context, chave, medicamentoId, horario);
            return;
        }
        Medicamento medicamento = database.medicamentoDao().buscarPorIdSync(medicamentoId);
        if (medicamento == null
                || !GeradorDeDoses.tratamentoAtivoEm(medicamento.getDataInicio(), medicamento.getDataFim(), instante)
                || !GeradorDeDoses.pertenceAoHorario(instante, horario)
                || !database.horarioDao().existeHorario(medicamentoId, horario)) {
            return;
        }

        RegistroDose dose = doses.buscarDoseNoInstante(medicamentoId, instante);
        if (ACAO_ADIAR.equals(acao)) {
            if (dose != null && dose.getStatus() != StatusDose.TOMADO
                    && agendarAdiado(context, intent, medicamentoId, horario)) {
                encerrarAlerta(context, chave, medicamentoId, horario);
            }
            return;
        }

        boolean adiado = ACAO_DISPARO_ADIADO.equals(acao) || intent.getBooleanExtra("adiado", false);
        try {
            publicarDosePendente(context, intent, chave, doses, dose, medicamentoId, instante, adiado);
        } finally {
            // O disparo atual deve aparecer mesmo se o sistema falhar ao agendar o próximo.
            if (!adiado) {
                AgendadorNotificacaoProxima.reagendar(context, medicamento, horario, instante);
            }
        }
    }

    private void publicarDosePendente(
            Context context, Intent intent, String chave, RegistroDoseDao doses, RegistroDose dose,
            long medicamentoId, long instante, boolean adiado
    ) {
        if (dose == null) {
            if (adiado) {
                return;
            }
            doses.inserirSeNaoExistir(new RegistroDose(medicamentoId, instante, null, StatusDose.PENDENTE));
        } else if (dose.getStatus() == StatusDose.TOMADO
                || (!adiado && dose.getStatus() == StatusDose.PERDIDO)) {
            return;
        }
        if (!NotificacaoUtils.avisoAtivo(context, chave)) {
            exibirLembrete(context, intent, chave);
        }
    }

    private void exibirLembrete(Context context, Intent origem, String chave) {
        NotificacaoUtils.criarCanal(context);

        String nome = valorOuPadrao(origem.getStringExtra("nome"), "Seu medicamento");
        String forma = valorOuPadrao(origem.getStringExtra("forma"), "Medicamento");
        String dosagem = valorOuPadrao(origem.getStringExtra("dosagem"), "Confira a dosagem cadastrada");
        String horario = valorOuPadrao(origem.getStringExtra("horario"), "--:--");
        String quantidade = origem.getStringExtra("quantidade");

        Intent abrirTela = new Intent(context, AlarmeActivity.class);
        abrirTela.putExtras(origem);
        abrirTela.putExtra(NotificacaoUtils.EXTRA_CHAVE_ALERTA, chave);
        abrirTela.setData(identidadeDaDose(origem));
        abrirTela.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        PendingIntent telaPendente = PendingIntent.getActivity(
                context,
                0,
                abrirTela,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Action acaoTomado = new NotificationCompat.Action.Builder(
                R.drawable.ic_medilembrete_marca, context.getString(R.string.alerta_marcar_tomado),
                criarAcaoPendente(context, origem, ACAO_TOMADO))
                .setAuthenticationRequired(true)
                .build();
        NotificationCompat.Action acaoAdiar = new NotificationCompat.Action.Builder(
                R.drawable.ic_clock, context.getString(R.string.alerta_adiar),
                criarAcaoPendente(context, origem, ACAO_ADIAR))
                .setAuthenticationRequired(true)
                .build();
        PendingIntent acaoDispensada = criarAcaoPendente(context, origem, ACAO_DISPENSADO);

        String resumo = forma + " • " + dosagem;
        if (quantidade != null && !quantidade.trim().isEmpty()) {
            resumo += " • " + quantidade;
        }

        NotificationCompat.Builder notificacao =
                new NotificationCompat.Builder(context, NotificacaoUtils.CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_medilembrete_marca)
                        .setLargeIcon(Icon.createWithResource(context, R.mipmap.ic_launcher))
                        .setContentTitle("Hora do medicamento: " + nome)
                        .setContentText(resumo)
                        .setStyle(new NotificationCompat.BigTextStyle()
                                .setBigContentTitle(nome)
                                .bigText(resumo + "\nHorário programado: " + horario))
                        .setColor(0xFF1A4FBF)
                        .setPriority(NotificationCompat.PRIORITY_MAX)
                        .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                                AudioManager.STREAM_ALARM)
                        .setVibrate(NotificacaoUtils.PADRAO_VIBRACAO)
                        .setOnlyAlertOnce(true)
                        .setCategory(NotificationCompat.CATEGORY_ALARM)
                        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                        .setPublicVersion(new NotificationCompat.Builder(context, NotificacaoUtils.CHANNEL_ID)
                                .setSmallIcon(R.drawable.ic_medilembrete_marca)
                                .setContentTitle("MedLembrete")
                                .setContentText("Hora do seu medicamento")
                                .setContentIntent(telaPendente)
                                .addAction(acaoTomado)
                                .addAction(acaoAdiar)
                                .build())
                        // O aviso pode sair da faixa flutuante, mas permanece na central
                        // até uma ação ou remoção explícita pelo usuário.
                        .setOngoing(false)
                        .setAutoCancel(false)
                        .setDeleteIntent(acaoDispensada)
                        .setContentIntent(telaPendente)
                        .addAction(acaoTomado)
                        .addAction(acaoAdiar);

        try {
            if (!NotificacaoUtils.notificacoesPermitidas(context)) {
                Log.w(TAG, "Notificações desabilitadas pelo sistema");
                return;
            }
            if (!NotificacaoUtils.canalPodeExibirNoTopo(context)) {
                Log.w(TAG, "Canal de lembretes sem prioridade alta; confira as configurações.");
            }
            Notification aviso = notificacao.build();
            // O Android encerra o toque repetitivo ao abrir a central ou remover o aviso.
            aviso.flags |= Notification.FLAG_INSISTENT;
            NotificacaoUtils.publicar(context, chave, aviso);
            VibracaoLembretes.iniciar(context, chave);
            Log.i(TAG, "Lembrete publicado: " + chave);
        } catch (SecurityException permissaoNegada) {
            Log.e(TAG, "Permissão de notificação negada", permissaoNegada);
        }
    }

    private void encerrarAlerta(Context context, String chave, long medicamentoId, String horario) {
        NotificacaoUtils.encerrar(context, chave);
        String tagLegada = AgendadorNotificacoes.tagDoHorario(medicamentoId, horario);
        NotificationManagerCompat notificacoes = NotificationManagerCompat.from(context);
        notificacoes.cancel(tagLegada, tagLegada.hashCode());
        notificacoes.cancel(tagLegada.hashCode());
    }

    private void cancelarAdiado(Context context, long medicamentoId, String horario) {
        AlarmManager alarmManager = context.getSystemService(AlarmManager.class);
        if (alarmManager != null) {
            AgendadorNotificacoes.cancelarAlarme(
                    context, alarmManager, medicamentoId, horario, ACAO_DISPARO_ADIADO);
        }
    }

    private boolean agendarAdiado(
            Context context, Intent origem, long medicamentoId, String horario
    ) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return false;
        }

        // Os extras mantêm o instante original. Somente o disparo muda.
        Intent lembreteAdiado = AgendadorNotificacoes.intentDeAlarme(
                context, medicamentoId, horario, ACAO_DISPARO_ADIADO).putExtras(origem);
        PendingIntent pendente = PendingIntent.getBroadcast(
                context, AgendadorNotificacoes.gerarRequestCode(medicamentoId, horario), lembreteAdiado,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AgendadorNotificacoes.agendarNoSistema(
                context, alarmManager, System.currentTimeMillis() + CINCO_MINUTOS_MS, pendente);
        return true;
    }

    private PendingIntent criarAcaoPendente(
            Context context, Intent origem, String acao
    ) {
        Intent acaoIntent = new Intent(context, LembreteReceiver.class);
        acaoIntent.setAction(acao);
        acaoIntent.setData(identidadeDaDose(origem));
        acaoIntent.putExtras(origem);

        return PendingIntent.getBroadcast(
                context,
                0,
                acaoIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private Uri identidadeDaDose(Intent origem) {
        return new Uri.Builder()
                .scheme("medilembrete")
                .authority("dose")
                .appendPath(Long.toString(origem.getLongExtra("medicamento_id", -1)))
                .appendPath(Long.toString(origem.getLongExtra("instante", -1)))
                .build();
    }

    private String valorOuPadrao(String valor, String padrao) {
        return valor == null || valor.trim().isEmpty() ? padrao : valor;
    }
}