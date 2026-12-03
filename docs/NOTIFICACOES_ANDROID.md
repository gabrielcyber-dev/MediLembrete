# Notificações e restrições do Android

O MedLembrete agenda lembretes com o AlarmManager. A entrega também depende das permissões e das políticas de economia de energia do aparelho.

## Verificações recomendadas

1. Permitir notificações para o MedLembrete.
2. Em Android 12 ou superior, permitir alarmes e lembretes (horários exatos), quando o aparelho apresentar essa opção.
3. Conferir se o fabricante não restringiu a execução em segundo plano ou o início automático do aplicativo.
4. Para testar, agendar um lembrete de teste para poucos minutos à frente e repetir com o aparelho bloqueado.

## "Pausar atividade do app se não for usado"

Essa opção é controlada pelo Android, não pelo MedLembrete. Quando o sistema hiberna um aplicativo, ele pode revogar permissões, interromper tarefas e cancelar alarmes agendados. O aplicativo não pode desativar essa política por conta própria.

Se o usuário depende dos lembretes, deve abrir as informações do aplicativo nas configurações do Android e desativar **Pausar atividade do app se não for usado** (o nome e o caminho podem variar conforme a versão e o fabricante). Também deve revisar as permissões de notificações e alarmes.

O MedLembrete deve explicar essa limitação de forma clara, sem prometer que os alarmes funcionarão se o próprio sistema suspender o aplicativo.
