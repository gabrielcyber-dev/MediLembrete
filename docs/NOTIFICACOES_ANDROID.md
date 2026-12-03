# Notificações e restrições do Android

O MedLembrete agenda lembretes com o AlarmManager. A entrega e a apresentação dos alertas também dependem das permissões e das políticas de economia de energia do aparelho.

## Verificações recomendadas

1. Permitir notificações para o MedLembrete.
2. Em Android 12 ou superior, permitir alarmes e lembretes (horários exatos), quando o aparelho apresentar essa opção.
3. Em Android 14 ou superior, permitir **Alarmes em tela cheia** para o MedLembrete, quando a opção estiver disponível nas informações/permissões especiais do aplicativo. Sem essa autorização, o sistema pode mostrar apenas a notificação flutuante (heads-up), sem abrir a tela do alarme automaticamente.
4. Conferir se o fabricante não restringiu a execução em segundo plano ou o início automático do aplicativo.
5. Para testar, agendar um lembrete de teste para poucos minutos à frente e repetir com o aparelho bloqueado.

## Comportamento esperado da notificação

- Com o aparelho bloqueado e a permissão de tela cheia concedida, o Android pode abrir a tela do alarme sobre a tela de bloqueio. O conteúdo sensível da notificação permanece oculto na tela bloqueada, conforme a privacidade configurada pelo usuário.
- Ao tocar em **Tomado** ou **Adiar 5 min**, o alerta atual é encerrado e a vibração é interrompida.
- Dispensar somente a faixa flutuante (heads-up) não deve concluir nem perder a dose: a notificação permanece na central e o alerta continua ativo.
- Se o usuário remover a notificação da central, a ação de remoção registra a dose como **perdida** e interrompe a vibração.
- A tela cheia depende da autorização e das decisões do Android/fabricante. O aplicativo não consegue garantir que o sistema acenderá a tela em todos os aparelhos ou estados de economia de energia.

## "Pausar atividade do app se não for usado"

Essa opção é controlada pelo Android, não pelo MedLembrete. Quando o sistema hiberna um aplicativo, ele pode revogar permissões, interromper tarefas e cancelar alarmes agendados. O aplicativo não pode desativar essa política por conta própria.

Se o usuário depende dos lembretes, deve abrir as informações do aplicativo nas configurações do Android e desativar **Pausar atividade do app se não for usado** (o nome e o caminho podem variar conforme a versão e o fabricante). Também deve revisar as permissões de notificações, alarmes e tela cheia.

O MedLembrete deve explicar essas limitações de forma clara, sem prometer que os alarmes funcionarão se o próprio sistema suspender o aplicativo.
