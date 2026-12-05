package com.example.medilembrete;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.medilembrete.data.AppDatabase;
import com.example.medilembrete.data.GeradorDeDoses;
import com.example.medilembrete.data.RegistroDoseRepository;
import com.example.medilembrete.data.entity.Medicamento;
import com.example.medilembrete.data.entity.RegistroDose;
import com.example.medilembrete.data.entity.StatusDose;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
    private LinearLayout listaDosesHoje;
    private final Map<Long, Medicamento> medicamentosPorId = new HashMap<>();
    private List<RegistroDose> dosesHoje = new ArrayList<>();

    private final android.os.Handler relogio = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable atualizarRelogio = new Runnable() {
        @Override
        public void run() {
            atualizarDia();
            atualizarProximo();
            relogio.postDelayed(this, 15000);
        }
    };
    private androidx.lifecycle.LiveData<RegistroDose> consultaProxima;
    private void atualizarProximo() {
        if (consultaProxima != null) consultaProxima.removeObservers(this);
        consultaProxima = AppDatabase.getInstance(this).registroDoseDao().proximaDosePendente(System.currentTimeMillis());
        consultaProxima.observe(this, dose -> {
            if (dose == null) { txtProximoLembrete.setText("Nenhum lembrete programado."); return; }
            Medicamento m = medicamentosPorId.get(dose.getMedicamentoId());
            txtProximoLembrete.setText((m == null ? "Próxima dose" : m.getNome()) + " · " + new SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(dose.getDataHoraProgramada()));
        });
    }
    @Override
    protected void onPause() {
        relogio.removeCallbacks(atualizarRelogio);
        super.onPause();
    }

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
        AgendadorNotificacoes.reagendarTodos(this);
        if (Build.VERSION.SDK_INT >= 31) {
            android.app.AlarmManager alarmManager =
                    getSystemService(android.app.AlarmManager.class);

            if (alarmManager != null && !alarmManager.canScheduleExactAlarms()) {
                new androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle("Permitir horários precisos")
                        .setMessage("Essa autorização ajuda o Android a entregar os lembretes mais perto do horário programado.")
                        .setNegativeButton("Depois", null)
                        .setPositiveButton("Abrir configurações", (dialog, which) -> {
                            try {
                                startActivity(new Intent(
                                        android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                        android.net.Uri.parse("package:" + getPackageName())
                                ));
                            } catch (Exception ignored) {
                                // Alguns fabricantes não disponibilizam essa tela específica.
                            }
                        })
                        .show();
            }
        }

        listaMedicamentos = findViewById(R.id.listaMedicamentos);
        txtTotalMedicamentos = findViewById(R.id.txtTotalMedicamentos);
        txtQuantidadeMedicamentos = findViewById(R.id.txtQuantidadeMedicamentos);
        txtTomadosHoje = findViewById(R.id.txtTomadosHoje);
        txtPendentesHoje = findViewById(R.id.txtPendentesHoje);
        txtProximoLembrete = findViewById(R.id.txtProximoLembrete);
        listaDosesHoje = findViewById(R.id.listaDosesHoje);

        AppDatabase.getInstance(this).medicamentoDao().listarTodos().observe(this, this::mostrarMedicamentos);

        findViewById(R.id.menuInicio).setOnClickListener(view -> {
            // A aba atual já é Início.
        });
        findViewById(R.id.menuMedicamentos).setOnClickListener(view ->
                NavegacaoPrincipal.irPara(this, MeusMedicamentosActivity.class));
        findViewById(R.id.menuHistorico).setOnClickListener(view ->
                NavegacaoPrincipal.irPara(this, HistoricoActivity.class));

        findViewById(R.id.btnPermitirTelaCheia).setOnClickListener(view -> abrirAcessoTelaCheia());

        Button btnAdicionar = findViewById(R.id.btnAdicionar);
        btnAdicionar.setOnClickListener(view -> {
            Intent intent = new Intent(this, CadastroMedicamentoActivity.class);
            startActivity(intent);
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        findViewById(R.id.btnPermitirTelaCheia).setVisibility(
                NotificacaoUtils.permiteTelaCheia(this) ? View.GONE : View.VISIBLE);
        relogio.removeCallbacks(atualizarRelogio);
        atualizarRelogio.run();
        // Ao voltar das configurações, refaz os alarmes com a permissão recém-concedida.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            android.app.AlarmManager alarmManager =
                    getSystemService(android.app.AlarmManager.class);

            if (alarmManager != null && alarmManager.canScheduleExactAlarms()) {
                AgendadorNotificacoes.reagendarTodos(this);
            }
        }
    }

    private void abrirAcessoTelaCheia() {
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        android.net.Uri.parse("package:" + getPackageName())));
            } catch (ActivityNotFoundException erro) {
                Toast.makeText(this, R.string.alerta_acesso_indisponivel, Toast.LENGTH_LONG).show();
            }
        }
    }

    private long diaObservado = Long.MIN_VALUE;
    private androidx.lifecycle.LiveData<Integer> tomadasObservadas;
    private androidx.lifecycle.LiveData<Integer> pendentesObservadas;
    private androidx.lifecycle.LiveData<List<RegistroDose>> agendaObservada;

    private void atualizarDia() {
        long agora = System.currentTimeMillis();
        long dia = GeradorDeDoses.inicioDoDia(agora);
        if (dia == diaObservado) {
            return;
        }
        diaObservado = dia;

        if (agendaObservada != null) {
            tomadasObservadas.removeObservers(this);
            pendentesObservadas.removeObservers(this);
            agendaObservada.removeObservers(this);
        }
        atualizarCabecalho(findViewById(R.id.txtSaudacao), findViewById(R.id.txtDataAtual));
        RegistroDoseRepository doses = new RegistroDoseRepository(AppDatabase.getInstance(this));
        doses.gerarDosesDoDia(dia, null);
        doses.gerarDosesDoDia(GeradorDeDoses.inicioDoDiaSeguinte(dia), null);
        tomadasObservadas = doses.tomadasNoDia(dia);
        pendentesObservadas = doses.pendentesNoDia(dia);
        agendaObservada = doses.dosesDoDia(dia);

        tomadasObservadas.observe(this, quantidade ->
                txtTomadosHoje.setText(String.valueOf(quantidade == null ? 0 : quantidade)));
        pendentesObservadas.observe(this, quantidade ->
                txtPendentesHoje.setText(String.valueOf(quantidade == null ? 0 : quantidade)));
        agendaObservada.observe(this, registros -> {
            dosesHoje = registros == null ? new ArrayList<>() : registros;
            renderizarAgendaDoDia();
        });
    }

    private void mostrarMedicamentos(List<Medicamento> medicamentos) {
        listaMedicamentos.removeAllViews();

        int quantidade = medicamentos == null ? 0 : medicamentos.size();
        medicamentosPorId.clear();
        if (medicamentos != null) {
            for (Medicamento medicamento : medicamentos) {
                medicamentosPorId.put(medicamento.getId(), medicamento);
            }
        }
        renderizarAgendaDoDia();
        atualizarProximo();

        txtTotalMedicamentos.setText(quantidade + " total");
        txtQuantidadeMedicamentos.setText(String.valueOf(quantidade));

        if (quantidade == 0) {
            TextView vazio = new TextView(this);
            vazio.setText("Você ainda não cadastrou medicamentos. Toque em “Adicionar medicamento” para começar.");
            vazio.setTextColor(Color.rgb(100, 116, 139));
            vazio.setTextSize(15);
            vazio.setPadding(dp(16), dp(24), dp(16), dp(24));
            listaMedicamentos.addView(vazio);
            return;
        }

        for (Medicamento medicamento : medicamentos) {
            listaMedicamentos.addView(criarCartaoMedicamento(medicamento));
        }
    }

    /**
     * Mostra a agenda do dia separada do histórico: doses futuras, tomadas e perdidas
     * ficam visíveis aqui, enquanto a aba Histórico mantém apenas registros concluídos.
     */
    private void renderizarAgendaDoDia() {
        if (listaDosesHoje == null) {
            return;
        }

        listaDosesHoje.removeAllViews();
        if (dosesHoje.isEmpty()) {
            TextView vazio = new TextView(this);
            vazio.setText("Nenhuma dose programada para hoje.");
            vazio.setTextColor(Color.rgb(100, 116, 139));
            vazio.setTextSize(14);
            vazio.setPadding(dp(4), dp(8), dp(4), dp(12));
            listaDosesHoje.addView(vazio);
            return;
        }

        SimpleDateFormat formatoHora =
                new SimpleDateFormat("HH:mm", Locale.getDefault());
        for (RegistroDose dose : dosesHoje) {
            listaDosesHoje.addView(criarCartaoDose(dose, formatoHora));
        }
    }

    private View criarCartaoDose(RegistroDose dose, SimpleDateFormat formatoHora) {
        LinearLayout cartao = new LinearLayout(this);
        cartao.setOrientation(LinearLayout.HORIZONTAL);
        cartao.setGravity(Gravity.CENTER_VERTICAL);
        cartao.setPadding(dp(14), dp(12), dp(14), dp(12));

        android.graphics.drawable.GradientDrawable fundo =
                new android.graphics.drawable.GradientDrawable();
        fundo.setColor(Color.WHITE);
        fundo.setCornerRadius(dp(14));
        fundo.setStroke(dp(1), Color.rgb(226, 232, 240));
        cartao.setBackground(fundo);

        LinearLayout.LayoutParams parametros =
                new LinearLayout.LayoutParams(-1, -2);
        parametros.bottomMargin = dp(8);
        cartao.setLayoutParams(parametros);

        LinearLayout informacoes = new LinearLayout(this);
        informacoes.setOrientation(LinearLayout.VERTICAL);
        cartao.addView(informacoes, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView horario = new TextView(this);
        horario.setText(formatoHora.format(dose.getDataHoraProgramada()));
        horario.setTextColor(Color.rgb(15, 23, 42));
        horario.setTextSize(16);
        horario.setTypeface(null, Typeface.BOLD);
        informacoes.addView(horario);

        Medicamento medicamento = medicamentosPorId.get(dose.getMedicamentoId());
        TextView nome = new TextView(this);
        nome.setText(medicamento == null ? "Medicamento" : medicamento.getNome());
        nome.setTextColor(Color.rgb(100, 116, 139));
        nome.setTextSize(13);
        nome.setPadding(0, dp(2), 0, 0);
        informacoes.addView(nome);

        int corStatus;
        String textoStatus;
        if (dose.getStatus() == StatusDose.TOMADO) {
            corStatus = Color.rgb(46, 125, 50);
            textoStatus = "Tomada";
        } else if (dose.getStatus() == StatusDose.PERDIDO) {
            corStatus = Color.rgb(180, 35, 24);
            textoStatus = "Perdida";
        } else {
            corStatus = Color.rgb(183, 121, 31);
            textoStatus = "Pendente";
        }

        TextView status = new TextView(this);
        status.setText(textoStatus);
        status.setTextColor(corStatus);
        status.setTextSize(12);
        status.setTypeface(null, Typeface.BOLD);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(10), dp(7), dp(10), dp(7));

        android.graphics.drawable.GradientDrawable fundoStatus =
                new android.graphics.drawable.GradientDrawable();
        fundoStatus.setColor(misturarComBranco(corStatus, 0.88f));
        fundoStatus.setCornerRadius(dp(20));
        status.setBackground(fundoStatus);
        cartao.addView(status);

        return cartao;
    }

    private int misturarComBranco(int cor, float proporcaoBranco) {
        int vermelho = Math.round(Color.red(cor) * (1 - proporcaoBranco)
                + 255 * proporcaoBranco);
        int verde = Math.round(Color.green(cor) * (1 - proporcaoBranco)
                + 255 * proporcaoBranco);
        int azul = Math.round(Color.blue(cor) * (1 - proporcaoBranco)
                + 255 * proporcaoBranco);
        return Color.rgb(vermelho, verde, azul);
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
