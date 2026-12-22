package com.example.medilembrete;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.NotificationManagerCompat;
import androidx.lifecycle.LiveData;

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
 * Tela inicial do MedLembrete.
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
    private long diaObservado = -1;
    private Boolean alarmesExatosAnteriores;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable atualizarAgenda = new Runnable() {
        @Override
        public void run() {
            long agora = System.currentTimeMillis();
            if (GeradorDeDoses.inicioDoDia(agora) != diaObservado) {
                observarAgenda(agora);
                gerarAgenda(agora);
            } else {
                dosesRepository.marcarAtrasadasComoPerdidas(agora, null);
            }
            handler.postDelayed(this, 30_000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        InsetsUtils.aplicar(this);

        NotificacaoUtils.criarCanal(this);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                    new String[]{Manifest.permission.POST_NOTIFICATIONS},
                    701
            );
        }
        listaMedicamentos = findViewById(R.id.listaMedicamentos);
        txtTotalMedicamentos = findViewById(R.id.txtTotalMedicamentos);
        txtQuantidadeMedicamentos = findViewById(R.id.txtQuantidadeMedicamentos);
        txtTomadosHoje = findViewById(R.id.txtTomadosHoje);
        txtPendentesHoje = findViewById(R.id.txtPendentesHoje);
        txtProximoLembrete = findViewById(R.id.txtProximoLembrete);

        TextView txtSaudacao = findViewById(R.id.txtSaudacao);
        TextView txtDataAtual = findViewById(R.id.txtDataAtual);
        atualizarCabecalho(txtSaudacao, txtDataAtual);

        AppDatabase db = AppDatabase.getInstance(this);

        dosesRepository = new RegistroDoseRepository(db);

        // LiveData atualiza a tela automaticamente quando o banco muda.
        db.medicamentoDao().listarTodos().observe(this, this::mostrarMedicamentos);

        findViewById(R.id.btnConfirmarDoses).setOnClickListener(view ->
                startActivity(new Intent(this, HistoricoActivity.class)));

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
        long agora = System.currentTimeMillis();
        atualizarCabecalho(findViewById(R.id.txtSaudacao), findViewById(R.id.txtDataAtual));
        observarAgenda(agora);
        gerarAgenda(agora);
        atualizarAvisoPermissoes();
        handler.removeCallbacks(atualizarAgenda);
        handler.postDelayed(atualizarAgenda, 30_000);

        boolean exatos = permiteAlarmesExatos();
        if (alarmesExatosAnteriores == null || alarmesExatosAnteriores != exatos) {
            AgendadorNotificacoes.reagendarTodos(this);
            alarmesExatosAnteriores = exatos;
        }
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(atualizarAgenda);
        super.onPause();
    }

    private void gerarAgenda(long agora) {
        dosesRepository.gerarDosesDoDia(agora, quantidade ->
                dosesRepository.marcarAtrasadasComoPerdidas(System.currentTimeMillis(), null));
    }

    private void observarAgenda(long agora) {
        if (tomadasHoje != null) tomadasHoje.removeObservers(this);
        if (pendentesHoje != null) pendentesHoje.removeObservers(this);
        if (proximaDose != null) proximaDose.removeObservers(this);

        diaObservado = GeradorDeDoses.inicioDoDia(agora);
        tomadasHoje = dosesRepository.tomadasNoDia(agora);
        pendentesHoje = dosesRepository.pendentesNoDia(agora);
        proximaDose = dosesRepository.proximaDose(agora);

        tomadasHoje.observe(this, quantidade -> txtTomadosHoje.setText(
                String.valueOf(quantidade == null ? 0 : quantidade)));
        pendentesHoje.observe(this, quantidade -> txtPendentesHoje.setText(
                String.valueOf(quantidade == null ? 0 : quantidade)));
        proximaDose.observe(this, dose -> {
            if (dose == null) {
                txtProximoLembrete.setText("Nenhuma dose futura na agenda de hoje.");
            } else {
                String horario = new SimpleDateFormat("HH:mm", Locale.getDefault())
                        .format(dose.getDataHoraProgramada());
                txtProximoLembrete.setText("Próxima dose programada para " + horario);
            }
        });
    }

    private boolean permiteAlarmesExatos() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true;
        AlarmManager manager = getSystemService(AlarmManager.class);
        return manager != null && manager.canScheduleExactAlarms();
    }

    private boolean canalHabilitado() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true;
        NotificationManager manager = getSystemService(NotificationManager.class);
        NotificationChannel canal = manager == null ? null :
                manager.getNotificationChannel(NotificacaoUtils.CHANNEL_ID);
        return canal != null && canal.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 701) atualizarAvisoPermissoes();
    }

    private void atualizarAvisoPermissoes() {
        Button aviso = findViewById(R.id.btnPermissoesLembrete);
        boolean notificacoes = NotificationManagerCompat.from(this).areNotificationsEnabled() && canalHabilitado();
        boolean exatos = permiteAlarmesExatos();
        aviso.setVisibility(notificacoes && exatos ? View.GONE : View.VISIBLE);
        if (!notificacoes) {
            aviso.setText("Notificações desativadas — abrir configurações");
        } else if (!exatos) {
            aviso.setText("Lembretes podem atrasar — permitir alarmes exatos");
        }
        aviso.setOnClickListener(view -> {
            Intent configuracoes;
            if (!notificacoes && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                configuracoes = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            } else if (notificacoes && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                configuracoes = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getPackageName()));
            } else {
                configuracoes = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName()));
            }
            try {
                startActivity(configuracoes);
            } catch (android.content.ActivityNotFoundException erro) {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + getPackageName())));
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
        nome.setTypeface(null, 1);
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
