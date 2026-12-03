package com.example.medilembrete;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.content.Intent;
import android.graphics.Typeface;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.LiveData;
import androidx.core.app.NotificationManagerCompat;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.GeradorDeDoses;
import com.example.medilembrete.data.RegistroDoseRepository;
import com.example.medilembrete.data.entity.Medicamento;
import com.example.medilembrete.data.entity.RegistroDose;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Tela inicial do MediLembrete.
 * Os medicamentos e os contadores são carregados do Room, sem dados fictícios no XML.
 */
public class MainActivity extends AppCompatActivity {

    private LinearLayout listaMedicamentos;
    private TextView txtTotalMedicamentos;
    private TextView txtQuantidadeMedicamentos;
    private TextView txtTomadosHoje;
    private TextView txtPendentesHoje;
    private TextView txtProximoLembrete;

    private RegistroDoseRepository dosesRepository;
    private LiveData<Integer> tomadasHoje;
    private LiveData<Integer> pendentesHoje;
    private LiveData<RegistroDose> proximaDose;
    private long diaObservado = Long.MIN_VALUE;
    private boolean horariosExatos;
    private final Handler relogio = new Handler(Looper.getMainLooper());
    private final Runnable atualizarRelogio = new Runnable() {
        @Override
        public void run() {
            atualizarPainel();
            relogio.postDelayed(this, 60_000 - System.currentTimeMillis() % 60_000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        InsetsUtils.aplicar(this);

        NotificacaoUtils.criarCanal(this);
        horariosExatos = podeAgendarComPrecisao();
        AgendadorNotificacoes.reagendarTodos(this);

        listaMedicamentos = findViewById(R.id.listaMedicamentos);
        txtTotalMedicamentos = findViewById(R.id.txtTotalMedicamentos);
        txtQuantidadeMedicamentos = findViewById(R.id.txtQuantidadeMedicamentos);
        txtTomadosHoje = findViewById(R.id.txtTomadosHoje);
        txtPendentesHoje = findViewById(R.id.txtPendentesHoje);
        txtProximoLembrete = findViewById(R.id.txtProximoLembrete);

        AppDatabase db = AppDatabase.getInstance(this);
        dosesRepository = new RegistroDoseRepository(db);
        db.medicamentoDao().listarTodos().observe(this, this::mostrarMedicamentos);

        findViewById(R.id.menuMedicamentos).setOnClickListener(view ->
                startActivity(new Intent(this, MeusMedicamentosActivity.class)));
        findViewById(R.id.menuHistorico).setOnClickListener(view ->
                startActivity(new Intent(this, HistoricoActivity.class)));

        Button btnAdicionar = findViewById(R.id.btnAdicionar);
        btnAdicionar.setOnClickListener(view -> {
            Intent intent = new Intent(this, CadastroMedicamentoActivity.class);
            startActivity(intent);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        boolean precisaoAtual = podeAgendarComPrecisao();
        if (precisaoAtual != horariosExatos) {
            horariosExatos = precisaoAtual;
            AgendadorNotificacoes.reagendarTodos(this);
        }
        atualizarPermissoes();
        atualizarRelogio.run();
    }

    @Override
    protected void onPause() {
        relogio.removeCallbacks(atualizarRelogio);
        super.onPause();
    }

    @Override
    public void onRequestPermissionsResult(int codigo, String[] permissoes, int[] resultados) {
        super.onRequestPermissionsResult(codigo, permissoes, resultados);
        atualizarPermissoes();
    }

    private boolean podeAgendarComPrecisao() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                || getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    private void atualizarPermissoes() {
        Button botao = findViewById(R.id.btnPermissoesLembrete);
        String acao;
        if (!NotificacaoUtils.lembretesHabilitados(this)) {
            botao.setText("Ativar notificações de medicamentos");
            acao = Settings.ACTION_APP_NOTIFICATION_SETTINGS;
        } else if (!horariosExatos) {
            botao.setText("Permitir alarmes em horários exatos");
            acao = Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM;
        } else if (Build.VERSION.SDK_INT >= 34
                && !getSystemService(NotificationManager.class).canUseFullScreenIntent()) {
            botao.setText("Permitir aviso na tela bloqueada");
            acao = Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT;
        } else {
            botao.setVisibility(View.GONE);
            return;
        }
        botao.setVisibility(View.VISIBLE);
        botao.setOnClickListener(view -> {
            if (Settings.ACTION_APP_NOTIFICATION_SETTINGS.equals(acao)
                    && Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                            != PackageManager.PERMISSION_GRANTED
                    && !getPreferences(MODE_PRIVATE).getBoolean("notificacoes_solicitadas", false)) {
                getPreferences(MODE_PRIVATE).edit().putBoolean("notificacoes_solicitadas", true).apply();
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 701);
                return;
            }
            Intent destino = new Intent(acao);
            if (Settings.ACTION_APP_NOTIFICATION_SETTINGS.equals(acao)) {
                if (Build.VERSION.SDK_INT >= 26) {
                    destino.putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                    if (NotificationManagerCompat.from(this).areNotificationsEnabled()) {
                        destino.setAction(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS);
                        destino.putExtra(Settings.EXTRA_CHANNEL_ID, NotificacaoUtils.CHANNEL_ID);
                    }
                } else {
                    destino.setAction(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    destino.setData(Uri.fromParts("package", getPackageName(), null));
                }
            } else {
                destino.setData(Uri.fromParts("package", getPackageName(), null));
            }
            try {
                startActivity(destino);
            } catch (android.content.ActivityNotFoundException erro) {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", getPackageName(), null)));
            }
        });
    }

    private void atualizarPainel() {
        long agora = System.currentTimeMillis();
        long dia = GeradorDeDoses.inicioDoDia(agora);
        if (dia != diaObservado) {
            diaObservado = dia;
            atualizarCabecalho(findViewById(R.id.txtSaudacao), findViewById(R.id.txtDataAtual));
            if (tomadasHoje != null) {
                tomadasHoje.removeObservers(this);
                pendentesHoje.removeObservers(this);
            }
            tomadasHoje = dosesRepository.tomadasNoDia(dia);
            pendentesHoje = dosesRepository.pendentesNoDia(dia);
            tomadasHoje.observe(this, total -> txtTomadosHoje.setText(String.valueOf(total)));
            pendentesHoje.observe(this, total -> txtPendentesHoje.setText(String.valueOf(total)));
            dosesRepository.gerarDosesDoDia(agora, quantidade ->
                    dosesRepository.marcarAtrasadasComoPerdidas(System.currentTimeMillis(), null));
        } else {
            dosesRepository.marcarAtrasadasComoPerdidas(agora, null);
        }
        if (proximaDose != null) {
            proximaDose.removeObservers(this);
        }
        proximaDose = dosesRepository.proximaDose(agora);
        proximaDose.observe(this, dose -> {
            if (dose == null) {
                txtProximoLembrete.setText("Nenhuma dose pendente programada para hoje.");
            } else {
                String horario = new SimpleDateFormat("HH:mm", Locale.getDefault())
                        .format(dose.getDataHoraProgramada());
                txtProximoLembrete.setText("Próxima dose programada para " + horario);
            }
        });
    }

    private void mostrarMedicamentos(List<Medicamento> medicamentos) {
        listaMedicamentos.removeAllViews();

        int quantidade = medicamentos == null ? 0 : medicamentos.size();
        txtTotalMedicamentos.setText(quantidade + " total");
        txtQuantidadeMedicamentos.setText(String.valueOf(quantidade));

        if (quantidade == 0) {
            TextView vazio = new TextView(this);
            vazio.setText("Você ainda não cadastrou medicamentos. Toque em “Adicionar medicamento” para começar.");
            vazio.setTextColor(Color.rgb(100, 116, 139));
            vazio.setTextSize(15);
            vazio.setPadding(16, 24, 16, 24);
            listaMedicamentos.addView(vazio);
            return;
        }

        for (Medicamento medicamento : medicamentos) {
            listaMedicamentos.addView(criarCartaoMedicamento(medicamento));
        }
    }

    private View criarCartaoMedicamento(Medicamento medicamento) {
        LinearLayout cartao = new LinearLayout(this);
        cartao.setOrientation(LinearLayout.HORIZONTAL);
        cartao.setGravity(android.view.Gravity.CENTER_VERTICAL);
        cartao.setPadding(dp(14), dp(14), dp(12), dp(14));
        android.graphics.drawable.GradientDrawable fundo = new android.graphics.drawable.GradientDrawable();
        fundo.setColor(Color.WHITE);
        fundo.setCornerRadius(dp(16));
        fundo.setStroke(dp(1), Color.rgb(226, 232, 240));
        cartao.setBackground(fundo);
        LinearLayout.LayoutParams parametros = new LinearLayout.LayoutParams(-1, -2);
        parametros.bottomMargin = dp(10);
        cartao.setLayoutParams(parametros);

        ImageView icone = new ImageView(this);
        icone.setImageResource(R.drawable.ic_medication);
        int corIcone;
        try {
            corIcone = Color.parseColor(medicamento.getCorIdentificacao());
        } catch (IllegalArgumentException erro) {
            corIcone = Color.rgb(255, 62, 0);
        }
        icone.setColorFilter(corIcone);
        icone.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        icone.setPadding(dp(13), dp(13), dp(13), dp(13));
        android.graphics.drawable.GradientDrawable fundoIcone = new android.graphics.drawable.GradientDrawable();
        fundoIcone.setColor(corIcone);
        fundoIcone.setAlpha(28);
        fundoIcone.setCornerRadius(dp(13));
        icone.setBackground(fundoIcone);
        cartao.addView(icone, new LinearLayout.LayoutParams(dp(52), dp(52)));

        LinearLayout informacoes = new LinearLayout(this);
        informacoes.setOrientation(LinearLayout.VERTICAL);
        informacoes.setPadding(dp(12), 0, 0, 0);
        cartao.addView(informacoes, new LinearLayout.LayoutParams(0, -2, 1));

        TextView nome = new TextView(this);
        nome.setText(medicamento.getNome());
        nome.setTextColor(Color.rgb(15, 23, 42));
        nome.setTextSize(16);
        nome.setTypeface(null, Typeface.BOLD);
        informacoes.addView(nome);

        String dosagem = medicamento.getDosagem() == null ? "" : medicamento.getDosagem();
        TextView detalhes = new TextView(this);
        detalhes.setText(dosagem + " · " + medicamento.getQuantidadePorDose() + " por dose");
        detalhes.setTextColor(Color.rgb(100, 116, 139));
        detalhes.setTextSize(13);
        detalhes.setPadding(0, dp(3), 0, dp(5));
        informacoes.addView(detalhes);

        TextView horario = new TextView(this);
        String frequencia = medicamento.getIntervaloHoras() == 24 ? "1 vez ao dia"
                : medicamento.getIntervaloHoras() + " em " + medicamento.getIntervaloHoras() + " horas";
        horario.setText(medicamento.getHorarioInicial() + "  ·  " + frequencia);
        horario.setTextColor(Color.rgb(26, 79, 191));
        horario.setTextSize(12);
        informacoes.addView(horario);

        TextView seta = new TextView(this);
        seta.setText("›");
        seta.setTextColor(Color.rgb(203, 213, 225));
        seta.setTextSize(25);
        cartao.addView(seta);

        cartao.setOnClickListener(v -> {
            Intent intent = new Intent(this, DetalheMedicamentoActivity.class);
            intent.putExtra("medicamento_id", medicamento.getId());
            startActivity(intent);
        });
        return cartao;
    }

    private void atualizarCabecalho(TextView saudacao, TextView data) {
        Calendar agora = Calendar.getInstance();
        int hora = agora.get(Calendar.HOUR_OF_DAY);
        String mensagem = hora < 12 ? "Bom dia" : (hora < 18 ? "Boa tarde" : "Boa noite");
        saudacao.setText(mensagem);
        data.setText(new SimpleDateFormat("EEEE, dd 'de' MMMM", new Locale("pt", "BR"))
                .format(agora.getTime()));
    }

    private int dp(int valor) {
        return (int) (valor * getResources().getDisplayMetrics().density + 0.5f);
    }
}
