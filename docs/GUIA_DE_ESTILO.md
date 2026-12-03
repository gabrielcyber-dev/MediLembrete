# Guia de estilo e Clean Code

Este documento define convenções simples para manter o MedLembrete legível e fácil de evoluir.

## Java

- Indentação de 4 espaços; não utilizar tabulações.
- Classes e interfaces em `PascalCase`.
- Métodos e variáveis em `camelCase`.
- Constantes em `UPPER_SNAKE_CASE`.
- Uma declaração por linha.
- Métodos devem ter uma responsabilidade clara.
- Evitar números e textos mágicos: usar constantes com nomes descritivos.
- Preferir retornos antecipados para reduzir blocos de `if` aninhados.
- Manter operações de banco de dados fora da thread principal.
- Activities cuidam da interação com a interface; repositórios coordenam operações de dados.
- DAOs concentram SQL e acesso às tabelas.

## XML

- Indentação de 4 espaços.
- IDs devem descrever a função do componente.
- Textos visíveis devem, sempre que possível, ficar em recursos de strings.
- Manter dimensões e cores reutilizáveis em recursos quando forem compartilhadas.
- Componentes interativos precisam de tamanho de toque confortável e descrição acessível quando necessário.

## Comentários

Comentários devem explicar intenção, regra de negócio ou decisão técnica que não seja óbvia pelo código.

Bom exemplo:

```java
// O ID preserva a identidade do registro e impede que a edição crie outro medicamento.
medicamento.setId(medicamentoId);
```

Evitar comentários que apenas repetem a instrução:

```java
// Define o nome.
medicamento.setNome(nome);
```

## Banco de dados

- Alterações que envolvam mais de uma tabela devem usar transação.
- Não remover migrações existentes sem avaliar instalações que já possuem dados.
- Consultas síncronas só devem ser chamadas em executores/threads de trabalho.
- Novas entidades devem declarar relações e índices necessários.

## Notificações e alarmes

- O canal deve ser criado antes de publicar notificações.
- Respeitar as permissões do Android e tratar sua ausência.
- O adiamento deve usar uma identidade de `PendingIntent` separada do lembrete recorrente.
- Ao editar ou excluir um medicamento, cancelar os alarmes antigos antes de reagendar.
- Validar comportamento em aparelho real: fabricantes podem personalizar heads-up, som, vibração e economia de bateria.

## Commits

Usar mensagens curtas no formato:

```text
tipo: descrição objetiva
```

Exemplos: `feat: adiciona cadastro de injeção`, `fix: corrige edição de medicamento`, `refactor: organiza repositório`.
