# MedLembrete

Aplicativo Android para organização de medicamentos e lembretes de horários. O projeto foi desenvolvido no contexto de um trabalho acadêmico e também é documentado como projeto de portfólio.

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
- Registro do histórico de doses, incluindo confirmação manual de doses atrasadas com o botão **Já tomei**.
- Lembretes de alta prioridade com ações para marcar como tomado ou adiar por cinco minutos.
- Reagendamento de lembretes após a reinicialização do aparelho.

A aparência do aviso flutuante depende da versão do Android, do fabricante e das configurações de notificações do dispositivo. O usuário precisa conceder as permissões solicitadas pelo sistema para receber os avisos e permitir horários exatos quando essa opção estiver disponível.

## Tecnologias

| Tecnologia | Utilização |
| --- | --- |
| Java | Lógica e regras da aplicação |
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
   git clone https://github.com/gabrielcyber-dev/MediLembrete.git
   ```

3. Abra a pasta do projeto no Android Studio.
4. Aguarde a sincronização do Gradle.
5. Conecte um dispositivo Android ou inicie um emulador.
6. Execute a configuração `app`.

O projeto utiliza `minSdk 23` e foi configurado para compilar com `compileSdk 35`. O comportamento de notificações e alarmes deve ser validado no dispositivo de destino, pois permissões e restrições variam conforme a versão do Android e o fabricante.

## Permissões e lembretes

O aplicativo utiliza permissões Android para:

- Exibir notificações.
- Vibrar durante o lembrete.
- Reagendar lembretes após a reinicialização.
- Solicitar alarmes com horário exato, quando permitido pelo Android.

Para que os lembretes funcionem como esperado, mantenha as notificações habilitadas e conceda a autorização de alarmes exatos nas configurações do aparelho. A tela inicial informa quando uma dessas autorizações está ausente.

Remover o aplicativo dos recentes normalmente não cancela alarmes registrados no sistema. Porém, alguns fabricantes restringem execução em segundo plano; forçar a parada nas configurações cancela alarmes e impede o recebimento até reabrir o app. Sem acesso a alarmes exatos, os lembretes podem atrasar.

### Teste beta (somente dados fictícios)

1. Cadastre um medicamento fictício com um horário alguns minutos no futuro.
2. Confira as permissões, retire o app dos recentes e aguarde com a tela bloqueada.
3. Ao receber o aviso, teste **Adiar 5 min**: o histórico deve manter o horário original.
4. Abra **Histórico** depois do horário, confirme **Já tomei** somente como simulação e confira se o registro muda para Tomado uma única vez.
5. Repita sem tocar no aviso e após reiniciar o aparelho. Não use Forçar parada como equivalente a remover dos recentes.

O APK de depuração é disponibilizado no artefato `MedLembrete-debug` do workflow Android build quando a compilação termina com sucesso. É destinado a testes, não a uso como única fonte de lembretes reais.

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

Projeto acadêmico de desenvolvimento Android, documentado para fins de estudo e portfólio.

## Próximas melhorias

- Ampliar testes automatizados dos fluxos de cadastro, edição, exclusão e agendamento.
- Validar notificações em diferentes fabricantes e versões do Android.
- Refinar acessibilidade, escalabilidade de fontes e layouts em diferentes tamanhos de tela.
- Evoluir o acompanhamento do histórico de doses.

## Licença

Projeto desenvolvido para fins acadêmicos e de portfólio.
