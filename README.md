# MedLembrete

Aplicativo Android para organização de medicamentos, agenda de horários e registro de doses. O MediLembrete começou como um projeto acadêmico em equipe e serve como estudo de caso de Java e Android para portfólio.

O MedLembrete busca ajudar pessoas que precisam manter uma rotina de medicamentos, com atenção especial à clareza das informações, à acessibilidade e à facilidade de uso por pessoas idosas.

> **Importante:** o aplicativo é uma ferramenta de organização e lembrete. Ele não prescreve medicamentos, não calcula doses e não substitui a orientação de profissionais de saúde.

## Objetivo

Facilitar o registro de medicamentos, a visualização dos horários e o acompanhamento das doses programadas em um único aplicativo.

## Funcionalidades

- Cadastro de medicamentos com nome, dosagem, forma farmacêutica e observações.
- Identificação visual por cor.
- Configuração de horário inicial, frequência e duração do tratamento.
- Prévia dos horários calculados a partir da frequência selecionada.
- Suporte a formas como comprimido, cápsula, líquido, loção, spray e injeção.
- Lista de medicamentos e tela de detalhes.
- Edição e exclusão de medicamentos.
- Persistência local dos dados com Room e SQLite.
- Histórico de doses tomadas e perdidas, com confirmação tardia no mesmo registro.
- Lembretes de alta prioridade com cartão de alerta e ações para confirmar, fechar ou adiar por cinco minutos.
- Reagendamento de lembretes após a reinicialização do aparelho.

A aparência do aviso flutuante depende da versão do Android, do fabricante e das configurações de notificações do dispositivo. O usuário precisa conceder as permissões solicitadas pelo sistema para receber os avisos e permitir horários exatos quando essa opção estiver disponível.

## Tecnologias

| Tecnologia | Utilização |
| --- | --- |
| Java 17 | Lógica e regras da aplicação |
| XML | Construção das interfaces Android |
| Android SDK | Recursos nativos, notificações e alarmes |
| Room | Camada de persistência local |
| SQLite | Banco de dados local |
| LiveData | Observação de alterações nos dados |
| Gradle | Configuração e compilação |
| Git e GitHub | Versionamento e colaboração |

## Arquitetura e organização

O código está organizado por responsabilidade:

```text
app/src/main/
├── AndroidManifest.xml
├── java/com/example/medilembrete/
│   ├── MainActivity.java
│   ├── CadastroMedicamentoActivity.java
│   ├── DetalheMedicamentoActivity.java
│   ├── MeusMedicamentosActivity.java
│   ├── HistoricoActivity.java
│   ├── AlarmeActivity.java
│   ├── LembreteReceiver.java
│   ├── AgendadorNotificacoes.java
│   ├── AgendadorNotificacaoProxima.java
│   ├── NotificacaoUtils.java
│   ├── VibracaoLembretes.java
│   ├── BootReceiver.java
│   ├── InsetsUtils.java
│   └── data/
│       ├── AppDatabase.java
│       ├── Converters.java
│       ├── GeradorDeDoses.java
│       ├── MedicamentoRepository.java
│       ├── MedicamentoValidator.java
│       ├── RegistroDoseRepository.java
│       ├── dao/
│       └── entity/
└── res/
    ├── drawable/
    ├── layout/
    └── values/
```

### Camadas principais

- **Interface:** Activities e layouts XML apresentam os dados e recebem as ações da pessoa usuária.
- **Repositórios:** concentram operações que envolvem mais de um DAO e transações.
- **DAOs:** definem as consultas e operações de persistência do Room.
- **Entidades:** representam as tabelas de medicamentos, horários e registros de doses.
- **Agendamento:** classes responsáveis por programar os lembretes e reagendá-los quando necessário.

## Banco de dados

O banco local é gerenciado pelo Room. As principais entidades são:

| Entidade | Responsabilidade |
| --- | --- |
| `Medicamento` | Armazena os dados e as configurações do medicamento |
| `Horario` | Armazena os horários associados a cada medicamento |
| `RegistroDose` | Registra a dose programada, seu status e quando foi confirmada |

O relacionamento entre horários/registros e medicamentos utiliza chave estrangeira. A exclusão de um medicamento remove os registros dependentes por meio de exclusão em cascata.

Mais detalhes sobre a modelagem estão em [docs/MODELAGEM.md](docs/MODELAGEM.md).

## Como executar

1. Instale o Android Studio.
2. Clone o repositório:

   ```bash
   git clone --branch codex/medilembrete-auditoria https://github.com/gabrielcyber-dev/MediLembrete.git
   ```

3. Abra a pasta do projeto no Android Studio.
4. Aguarde a sincronização do Gradle.
5. Conecte um dispositivo Android ou inicie um emulador.
6. Execute a configuração `app`.

O projeto utiliza `minSdk 23` e foi configurado para compilar com `compileSdk 35`. O comportamento de notificações e alarmes deve ser validado no dispositivo de destino, pois permissões e restrições variam conforme a versão do Android e o fabricante.

### Compilação e testes pelo terminal

Com JDK 17, Android SDK 35 e Gradle configurados:

```bash
./gradlew testDebugUnitTest assembleDebug lintDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Para executar os testes instrumentados com um dispositivo conectado: `./gradlew connectedDebugAndroidTest`. A presença dos testes no repositório não significa que tenham sido executados com sucesso na versão atual.

## Permissões e lembretes

O aplicativo utiliza permissões Android para:

- Exibir notificações.
- Vibrar durante o lembrete.
- Reagendar lembretes após a reinicialização.
- Solicitar alarmes com horário exato, quando permitido pelo Android.

Para que os lembretes funcionem como esperado, mantenha as notificações habilitadas e conceda a autorização de alarmes exatos nas configurações do aparelho, caso o sistema solicite.

### Demonstração e estado da validação

1. Cadastre um medicamento fictício, confira os horários calculados e reabra o app para ver o cadastro persistido.
2. Com o app aberto e as notificações autorizadas, programe um lembrete para alguns minutos à frente. Ao receber o aviso, use **Marcar como tomado** e compare o horário programado com a hora de confirmação no **Histórico**.
3. Em outro lembrete, teste **Adiar 5 min** e confira se a confirmação ainda atualiza a mesma dose.

A revisão com Java 17 e Android SDK 35 passou em compilação, lint e testes unitários no [GitHub Actions](https://github.com/gabrielcyber-dev/MediLembrete/actions/runs/47541396125). A entrega após remover o app dos recentes ainda apresenta falha no aparelho de teste. Uma dose vencida sem confirmação ou dispensa pode permanecer como **Pendente**. O [roteiro de diagnóstico](docs/NOTIFICACOES_ANDROID.md) mostra como separar o agendamento do Android, a execução do receptor e a exibição da notificação.

## Diretrizes de código

O projeto adota as seguintes convenções:

- Java com indentação de 4 espaços e nomes em `camelCase` para métodos e variáveis.
- Classes e interfaces em `PascalCase`.
- Constantes em `UPPER_SNAKE_CASE`.
- XML indentado em 4 espaços, com atributos organizados e IDs descritivos.
- Métodos curtos, com uma responsabilidade principal.
- Comentários para explicar regras de negócio, decisões técnicas e comportamentos que não sejam óbvios.
- Mensagens de commit no formato `tipo: descrição`, por exemplo `fix: corrige edição de medicamento`.

## Padrão de código

As convenções de formatação e comentários estão documentadas em [docs/GUIA_DE_ESTILO.md](docs/GUIA_DE_ESTILO.md). O repositório também inclui `.editorconfig` para padronizar indentação e finais de linha nos editores compatíveis.

## Contexto do projeto

Projeto acadêmico desenvolvido em equipe, com assistência de IA durante a implementação, os testes e a revisão. O histórico do Git preserva as contribuições do grupo e inclui atribuições explícitas de assistência, como nas mudanças de [modelagem com Room](https://github.com/gabrielcyber-dev/MediLembrete/commit/38c7efc) e [cadastro de medicamentos](https://github.com/gabrielcyber-dev/MediLembrete/commit/d995a36).

Para ler o código pela primeira vez, comece por `MedicamentoValidator` e `GeradorDeDoses`, junto com os testes unitários. Depois siga o cadastro em `CadastroMedicamentoActivity`, a gravação em `MedicamentoRepository` e o histórico em `RegistroDoseDao`. O fluxo de lembretes começa em `AgendadorNotificacoes` e chega a `LembreteReceiver`.

## Próximas melhorias

- Ampliar testes automatizados dos fluxos de cadastro, edição, exclusão e agendamento.
- Validar notificações em diferentes fabricantes e versões do Android.
- Refinar acessibilidade, escalabilidade de fontes e layouts em diferentes tamanhos de tela.
- Evoluir o acompanhamento do histórico de doses.

## Licença

Projeto desenvolvido para fins acadêmicos e de portfólio.
