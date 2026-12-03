package com.example.medilembrete.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

/**
 * Entidade principal do cadastro de medicamentos.
 *
 * Os horários individuais ficam na entidade Horario. Esta classe guarda
 * as configurações gerais usadas para montar a rotina do medicamento.
 */
@Entity(tableName = "medicamentos")
public class Medicamento {

    @PrimaryKey(autoGenerate = true)
    private long id;

    @NonNull
    @ColumnInfo(name = "nome")
    private String nome;

    @ColumnInfo(name = "dosagem")
    private String dosagem;

    @ColumnInfo(name = "quantidade_por_dose")
    private int quantidadePorDose;

    @ColumnInfo(name = "data_inicio")
    private long dataInicio;

    @ColumnInfo(name = "data_fim")
    private Long dataFim;

    @ColumnInfo(name = "observacoes")
    private String observacoes;

    @NonNull
    @ColumnInfo(name = "forma", defaultValue = "'Comprimido'")
    private String forma;

    @NonNull
    @ColumnInfo(name = "cor_identificacao", defaultValue = "'#FF3E00'")
    private String corIdentificacao;

    @NonNull
    @ColumnInfo(name = "horario_inicial", defaultValue = "'08:00'")
    private String horarioInicial;

    @ColumnInfo(name = "intervalo_horas", defaultValue = "24")
    private int intervaloHoras;

    @ColumnInfo(name = "duracao_dias")
    private Integer duracaoDias;

    public Medicamento(
            @NonNull String nome,
            String dosagem,
            int quantidadePorDose,
            long dataInicio,
            Long dataFim,
            String observacoes,
            @NonNull String forma,
            @NonNull String corIdentificacao,
            @NonNull String horarioInicial,
            int intervaloHoras,
            Integer duracaoDias
    ) {
        this.nome = nome;
        this.dosagem = dosagem;
        this.quantidadePorDose = quantidadePorDose;
        this.dataInicio = dataInicio;
        this.dataFim = dataFim;
        this.observacoes = observacoes;
        this.forma = forma;
        this.corIdentificacao = corIdentificacao;
        this.horarioInicial = horarioInicial;
        this.intervaloHoras = intervaloHoras;
        this.duracaoDias = duracaoDias;
    }

    /**
     * Construtor de compatibilidade para pontos antigos do projeto.
     * O Room utiliza o construtor principal, por isso este é ignorado.
     */
    @Ignore
    public Medicamento(
            @NonNull String nome,
            String dosagem,
            int quantidadePorDose,
            long dataInicio,
            Long dataFim,
            String observacoes
    ) {
        this(
                nome,
                dosagem,
                quantidadePorDose,
                dataInicio,
                dataFim,
                observacoes,
                "Comprimido",
                "#FF3E00",
                "08:00",
                24,
                null
        );
    }

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    @NonNull
    public String getNome() {
        return nome;
    }

    public void setNome(@NonNull String nome) {
        this.nome = nome;
    }

    public String getDosagem() {
        return dosagem;
    }

    public void setDosagem(String dosagem) {
        this.dosagem = dosagem;
    }

    public int getQuantidadePorDose() {
        return quantidadePorDose;
    }

    public void setQuantidadePorDose(int quantidadePorDose) {
        this.quantidadePorDose = quantidadePorDose;
    }

    public String formatarQuantidadePorDose() {
        boolean singular = quantidadePorDose == 1;
        String unidade;
        switch (forma) {
            case "Comprimido":
                unidade = singular ? "comprimido" : "comprimidos";
                break;
            case "Cápsula":
                unidade = singular ? "cápsula" : "cápsulas";
                break;
            case "Líquido":
                unidade = "mL";
                break;
            default:
                unidade = singular ? "aplicação" : "aplicações";
        }
        return quantidadePorDose + " " + unidade;
    }

    public long getDataInicio() {
        return dataInicio;
    }

    public void setDataInicio(long dataInicio) {
        this.dataInicio = dataInicio;
    }

    public Long getDataFim() {
        return dataFim;
    }

    public void setDataFim(Long dataFim) {
        this.dataFim = dataFim;
    }

    public String getObservacoes() {
        return observacoes;
    }

    public void setObservacoes(String observacoes) {
        this.observacoes = observacoes;
    }

    @NonNull
    public String getForma() {
        return forma;
    }

    public void setForma(@NonNull String forma) {
        this.forma = forma;
    }

    @NonNull
    public String getCorIdentificacao() {
        return corIdentificacao;
    }

    public void setCorIdentificacao(@NonNull String corIdentificacao) {
        this.corIdentificacao = corIdentificacao;
    }

    @NonNull
    public String getHorarioInicial() {
        return horarioInicial;
    }

    public void setHorarioInicial(@NonNull String horarioInicial) {
        this.horarioInicial = horarioInicial;
    }

    public int getIntervaloHoras() {
        return intervaloHoras;
    }

    public void setIntervaloHoras(int intervaloHoras) {
        this.intervaloHoras = intervaloHoras;
    }

    public Integer getDuracaoDias() {
        return duracaoDias;
    }

    public void setDuracaoDias(Integer duracaoDias) {
        this.duracaoDias = duracaoDias;
    }
}