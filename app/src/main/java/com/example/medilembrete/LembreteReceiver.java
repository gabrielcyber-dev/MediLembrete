package com.example.medilembrete;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.service.notification.StatusBarNotification;
import android.util.Log;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.GeradorDeDoses;
import com.example.medilembrete.data.entity.Horario;
import com.example.medilembrete.data.entity.Medicamento;
import com.example.medilembrete.data.entity.RegistroDose;
import com.example.medilembrete.data.entity.StatusDose;

import java.util.concurrent.TimeUnit;

/** Recebe alarmes do sistema e confirmações de doses, mesmo sem uma Activity aberta. */
public class LembreteReceiver extends BroadcastReceiver {

    public static final String ACAO_TOMADO = "com.example.medilembrete.TOMADO";
    public static final String ACAO_ADIAR = "com.example.medilembrete.ADIAR";
    private static final String ACAO_ADIADO = "com.example.medilembrete.ADIADO";

    private static final String TAG = "LembreteReceiver";
    private static final int ID_NOTIFICACAO = 1;
    private static final long CINCO_MINUTOS_MS = TimeUnit.MINUTES.toMillis(5);

    @Override
    public void onReceive(Context context, Intent intent) {
        Context app = context.getApplicationContext();
        // O processo pode ter acabado de ser iniciado pelo sistema. Mantemos
        // o broadcast ativo até concluir as operações curtas no Room e no AlarmManager.
        PendingResult resultado = goAsync();
        AgendadorNotificacoes.executor.execute(() -> {
            try {
                processarLembrete(app, intent);
            } catch (RuntimeException erro) {
                Log.e(TAG, "Falha ao processar lembrete", erro);
            } finally {
                resultado.finish();
            }
        });
    }

    private void processarLembrete(Context context, Intent intent) {
        long medicamentoId = intent.getLongExtra("medicamento_id", -1);
        long instante = intent.getLongExtra("instante", -1);
        if (medicamentoId <= 0 || instante <= 0) return;

        AppDatabase database = AppDatabase.getInstance(context);
        RegistroDose dose = database.registroDoseDao()
                .buscarDoseNoInstante(medicamentoId, instante);
        String acao = intent.getAction();

        if (ACAO_TOMADO.equals(acao)) {
            // Uma confirmação manual nunca cria uma dose futura nem altera
            // a data de uma dose já confirmada.
            if (dose != null && instante <= System.currentTimeMillis()) {
                database.registroDoseDao().marcarComoTomada(
                        dose.getId(), System.currentTimeMillis());
                encerrarAlerta(context, medicamentoId, instante);
                cancelarAdiado(context, medicamentoId, instante);
                if (intent.getData() == null && intent.hasExtra("horario")) {
                    cancelarAvisoLegado(context, medicamentoId, intent.getStringExtra("horario"));
                }
            }
            return;
        }

        Medicamento medicamento = database.medicamentoDao().buscarPorIdSync(medicamentoId);
        String horario = intent.getStringExtra("horario");
        if (medicamento == null || horario == null
                || !GeradorDeDoses.tratamentoAtivoEm(
                        medicamento.getDataInicio(), medicamento.getDataFim(), instante)
                || !horarioContinuaCadastrado(database, medicamentoId, horario)
                || GeradorDeDoses.instanteDaDose(instante, horario) != instante) {
            return;
        }

        if (acao == null) {
            // Reprograma antes de exibir o aviso; não depende do usuário abrir o app.
            AgendadorNotificacaoProxima.reagendar(context, medicamento, horario);
        }

        if (dose == null) {
            database.registroDoseDao().inserirSeNaoExistir(
                    new RegistroDose(medicamentoId, instante, null, StatusDose.PENDENTE));
            dose = database.registroDoseDao().buscarDoseNoInstante(medicamentoId, instante);
        }

        if (dose == null || dose.getStatus() == StatusDose.TOMADO) {
            return;
        }

        if (ACAO_ADIAR.equals(acao)) {
            encerrarAlerta(context, medicamentoId, instante);
            agendarAdiado(context, intent);
            return;
        }

        if (acao == null || ACAO_ADIADO.equals(acao)) {
            // Atualiza os detalhes se o medicamento foi editado após o agendamento.
            Intent dados = new Intent(intent);
            dados.putExtra("nome", medicamento.getNome());
            dados.putExtra("dosagem", medicamento.getDosagem());
            dados.putExtra("forma", medicamento.getForma());
            dados.putExtra("quantidade", String.valueOf(medicamento.getQuantidadePorDose()));
            dados.putExtra("observacoes", medicamento.getObservacoes());
            exibirLembrete(context, dados, medicamentoId, instante);
        }
    }

    private boolean horarioContinuaCadastrado(AppDatabase db, long medicamentoId, String horario) {
        for (Horario cadastrado : db.horarioDao().listarPorMedicamentoSync(medicamentoId)) {
            if (horario.equals(cadastrado.getHorario())) return true;
        }
        return false;
    }

    /** Usado pelo histórico; preserva a identidade da dose original. */
    static void confirmarPeloHistorico(Context context, RegistroDose dose) {
        Intent intent = new Intent(context, LembreteReceiver.class);
        intent.setAction(ACAO_TOMADO);
        intent.setData(uriDose(dose.getMedicamentoId(), dose.getDataHoraProgramada()));
        intent.putExtra("medicamento_id", dose.getMedicamentoId());
        intent.putExtra("instante", dose.getDataHoraProgramada());
        context.sendBroadcast(intent);
    }

    private void exibirLembrete(Context context, Intent origem, long medicamentoId, long instante) {
        NotificacaoUtils.criarCanal(context);
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            Log.w(TAG, "Notificações desativadas pelo usuário.");
            return;
        }

        String nome = valorOuPadrao(origem.getStringExtra("nome"), "Seu medicamento");
        String forma = valorOuPadrao(origem.getStringExtra("forma"), "Medicamento");
        String dosagem = valorOuPadrao(origem.getStringExtra("dosagem"), "Confira a dosagem cadastrada");
        String horario = valorOuPadrao(origem.getStringExtra("horario"), "--:--");
        String quantidade = origem.getStringExtra("quantidade");

        Intent abrirTela = new Intent(context, AlarmeActivity.class);
        abrirTela.setData(uriDose(medicamentoId, instante));
        abrirTela.putExtras(origem);
        abrirTela.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);

        PendingIntent telaPendente = PendingIntent.getActivity(
                context, 0, abrirTela,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        PendingIntent acaoTomado = criarAcaoPendente(context, origem, ACAO_TOMADO);
        PendingIntent acaoAdiar = criarAcaoPendente(context, origem, ACAO_ADIAR);

        String resumo = forma + " • " + dosagem;
        if (quantidade != null && !quantidade.trim().isEmpty()) {
            resumo += " • " + quantidade;
        }

        NotificationCompat.Builder notificacao =
                new NotificationCompat.Builder(context, NotificacaoUtils.CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_medication)
                        .setContentTitle("Lembrete: " + nome)
                        .setContentText(resumo)
                        .setStyle(new NotificationCompat.BigTextStyle()
                                .setBigContentTitle(nome)
                                .bigText(resumo + "\nHorário programado: " + horario))
                        .setColor(0xFF1A4FBF)
                        .setPriority(NotificationCompat.PRIORITY_MAX)
                        .setDefaults(NotificationCompat.DEFAULT_SOUND | NotificationCompat.DEFAULT_VIBRATE)
                        .setOnlyAlertOnce(false)
                        .setCategory(NotificationCompat.CATEGORY_ALARM)
                        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                        .setContentIntent(telaPendente)
                        .addAction(R.drawable.ic_medication, "Já tomei", acaoTomado)
                        .addAction(R.drawable.ic_clock, "Adiar 5 min", acaoAdiar);

        try {
            NotificationManagerCompat.from(context).notify(
                    tagDose(medicamentoId, instante), ID_NOTIFICACAO, notificacao.build());
        } catch (SecurityException permissaoNegada) {
            Log.w(TAG, "Permissão de notificação indisponível.", permissaoNegada);
        }
    }

    private void agendarAdiado(Context context, Intent origem) {
        AlarmManager alarmManager = context.getSystemService(AlarmManager.class);
        if (alarmManager == null) return;

        // O novo disparo NÃO muda o instante programado no histórico.
        PendingIntent pendente = criarAcaoPendente(context, origem, ACAO_ADIADO);
        AgendadorNotificacoes.agendarNoSistema(
                alarmManager, System.currentTimeMillis() + CINCO_MINUTOS_MS, pendente);
    }

    private static void cancelarAdiado(Context context, long medicamentoId, long instante) {
        AlarmManager manager = context.getSystemService(AlarmManager.class);
        if (manager == null) return;
        Intent intent = new Intent(context, LembreteReceiver.class);
        intent.setAction(ACAO_ADIADO);
        intent.setData(uriDose(medicamentoId, instante));
        PendingIntent pendente = PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pendente != null) {
            manager.cancel(pendente);
            pendente.cancel();
        }
    }

    private PendingIntent criarAcaoPendente(Context context, Intent origem, String acao) {
        Intent intent = new Intent(context, LembreteReceiver.class);
        intent.setAction(acao);
        intent.setData(uriDose(origem.getLongExtra("medicamento_id", -1),
                origem.getLongExtra("instante", -1)));
        intent.putExtras(origem);
        return PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static Uri uriDose(long medicamentoId, long instante) {
        return Uri.parse("medlembrete://dose/" + medicamentoId + "/" + instante);
    }

    private static String tagDose(long medicamentoId, long instante) {
        return "dose:" + medicamentoId + ":" + instante;
    }

    private static void encerrarAlerta(Context context, long medicamentoId, long instante) {
        NotificationManagerCompat.from(context).cancel(tagDose(medicamentoId, instante), ID_NOTIFICACAO);
    }

    private static void cancelarAvisoLegado(Context context, long medicamentoId, String horario) {
        NotificationManagerCompat.from(context).cancel((medicamentoId + "|" + horario).hashCode());
    }

    static void cancelarAlertasDoMedicamento(Context context, long medicamentoId) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) return;
        String prefixo = "dose:" + medicamentoId + ":";
        for (StatusBarNotification aviso : manager.getActiveNotifications()) {
            if (aviso.getTag() != null && aviso.getTag().startsWith(prefixo)) {
                manager.cancel(aviso.getTag(), aviso.getId());
            }
        }
    }

    private String valorOuPadrao(String valor, String padrao) {
        return valor == null || valor.trim().isEmpty() ? padrao : valor;
    }
}
