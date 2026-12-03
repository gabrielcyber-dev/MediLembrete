# Modelagem do banco de dados — MediLembrete

O aplicativo usa **Room sobre SQLite** para armazenar medicamentos, horários recorrentes e registros de doses. O banco atual possui três entidades e está na **versão 4** (AppDatabase).

## Entidades

### medicamentos — Medicamento

| Coluna | Tipo | Descrição |
|---|---|---|
| id | long (PK, autoincremento) | Identificador do medicamento |
| nome | String | Nome do medicamento |
| dosagem | String, opcional | Dosagem informada, por exemplo, 50 mg ou 10 ml |
| quantidade_por_dose | int | Quantidade por dose |
| data_inicio | long (epoch millis) | Início do tratamento |
| data_fim | Long, opcional | Fim do tratamento; nulo representa uso contínuo |
| observacoes | String, opcional | Anotações livres |
| forma | String | Forma farmacêutica; padrão: Comprimido |
| cor_identificacao | String | Cor usada para identificar visualmente o medicamento |
| horario_inicial | String | Horário inicial configurado no cadastro |
| intervalo_horas | int | Intervalo configurado entre doses |
| duracao_dias | Integer, opcional | Duração informada em dias |

### horarios — Horario

Um medicamento pode possuir vários horários recorrentes, como 08:00, 14:00 e 20:00.

| Coluna | Tipo | Descrição |
|---|---|---|
| id | long (PK, autoincremento) | Identificador do horário |
| medicamento_id | long (FK) | Medicamento ao qual o horário pertence |
| horario | String (HH:mm) | Horário recorrente, por exemplo, 08:00 |

A chave estrangeira aponta para medicamentos.id, com exclusão em cascata. A coluna medicamento_id possui índice.

### registros_dose — RegistroDose

Cada linha representa uma dose específica, em uma data e horário determinados.

| Coluna | Tipo | Descrição |
|---|---|---|
| id | long (PK, autoincremento) | Identificador do registro |
| medicamento_id | long (FK) | Medicamento relacionado |
| data_hora_programada | long (epoch millis) | Data e hora em que a dose deveria ser tomada |
| data_hora_registro | Long, opcional | Instante em que a dose foi marcada como tomada |
| status | StatusDose | Estado: PENDENTE, TOMADO ou PERDIDO |

A chave estrangeira aponta para medicamentos.id, com exclusão em cascata. As colunas medicamento_id e data_hora_programada possuem índices.

## Decisões de modelagem

- Os horários recorrentes são armazenados como texto no formato HH:mm. Eles não representam um dia específico.
- O registro de uma dose armazena data e hora completas em epoch millis. Assim, a dose das 08:00 de hoje é diferente da dose das 08:00 de ontem, permitindo consultas por período e histórico cronológico.
- Datas são armazenadas como long (epoch millis), o que facilita comparações, ordenação e filtros SQL.
- StatusDose é um enum convertido para texto pelo Converters.
- A exclusão de um medicamento remove seus horários e registros de dose por meio das chaves estrangeiras com onDelete = CASCADE.
- A geração diária consulta os medicamentos ativos no período, combina seus horários com a data e cria registros pendentes.
- RegistroDoseDao.inserirSeNaoExistir() verifica, dentro de uma transação, se já existe uma dose para o mesmo medicamento e instante programado antes de inserir. A entidade não declara um índice único composto para essa combinação; a prevenção de duplicidade está implementada nessa operação transacional.

## Camada de dados

### AppDatabase

- Banco: medilembrete_db.
- Versão atual: **4**.
- Expõe os DAOs de medicamentos, horários e registros de dose.
- Disponibiliza AppDatabase.executor, um executor compartilhado para operações síncronas em segundo plano.
- Não utiliza fallbackToDestructiveMigration().

### Migrações

O banco declara duas migrações:

- MIGRATION_2_3
- MIGRATION_3_4

Ambas chamam garantirColunasDaInterface(), que consulta PRAGMA table_info(medicamentos) e adiciona somente as colunas ausentes. Essa verificação foi criada porque diferentes esquemas circularam durante o desenvolvimento nas versões 2 e 3.

**Limite atual:** não há uma migração declarada da versão 1 para a versão 2. Caso exista uma instalação distribuída com banco v1, será necessário implementar e testar esse caminho antes de atualizar essa instalação para a versão atual.

### Repositórios e DAOs

- **MedicamentoRepository** coordena cadastro e edição do medicamento com seus horários. As alterações nas duas tabelas são executadas em uma transação, no executor de segundo plano.
- **RegistroDoseRepository** gera doses do dia, consulta agenda e histórico e atualiza o status das doses. As escritas são executadas em segundo plano e podem retornar resultados por callback.
- **DAOs** concentram as consultas e operações SQL. Consultas que retornam LiveData podem ser observadas pela interface; consultas síncronas e escritas devem ocorrer em uma thread de trabalho. Algumas telas observam consultas simples diretamente dos DAOs, enquanto operações que coordenam várias tabelas passam pelos repositórios.

### Geração de doses

GeradorDeDoses concentra cálculos de data e horário sem depender do Android ou do banco. Entre seus métodos estão:

- inicioDoDia(instante) e inicioDoDiaSeguinte(instante): limites do dia consultado.
- instanteDaDose(dia, "HH:mm"): combina uma data com um horário válido.
- instantesDoDia(dia, horarios): converte e ordena horários, removendo repetições.
- tratamentoAtivoEm(dataInicio, dataFim, instante): verifica se o tratamento cobre o instante.

RegistroDoseRepository.gerarDosesDoDia(dia, callback) consulta os tratamentos que cruzam o dia, converte os horários válidos e tenta inserir cada dose como PENDENTE. Uma dose já existente é ignorada, preservando seu status.

## Consultas e operações de dose

| Operação | Finalidade |
|---|---|
| listarPorPeriodo(inicio, fim) | Agenda e histórico por intervalo |
| contarPorStatusNoPeriodo(status, inicio, fim) | Contadores de doses tomadas, pendentes ou perdidas |
| proximaDosePendente(agora) | Localiza a próxima dose pendente |
| historicoPorMedicamento(id) / historicoCompleto() | Consulta do histórico |
| inserirSeNaoExistir(dose) | Evita duplicação na geração da agenda |
| marcarComoTomada(id, instante) | Marca uma dose como tomada sem sobrescrever uma já tomada |
| marcarDoseDoAlarmeComoTomada(...) | Confirma a dose acionada pelo lembrete |
| marcarPendentesAtrasadasComoPerdidas(limite) | Atualiza doses pendentes cujo horário já passou |

## Melhorias técnicas recomendadas

1. Habilitar a exportação dos esquemas Room e versioná-los para facilitar a revisão das migrações.
2. Criar testes instrumentados específicos para as migrações 2→3 e 3→4, inclusive para os dois formatos de esquema da versão 3.
3. Avaliar um índice único composto em (medicamento_id, data_hora_programada), com migração e tratamento de conflitos, para reforçar a prevenção de duplicidade também no nível do banco.
4. Implementar uma migração 1→2 caso seja confirmada a existência de instalações antigas nessa versão.
5. Validar os fluxos de persistência e agendamento em emuladores e aparelhos com diferentes versões do Android.
