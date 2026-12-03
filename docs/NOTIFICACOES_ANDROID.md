# Notificações e restrições do Android

O MedLembrete agenda lembretes com o AlarmManager. A entrega e a apresentação dos alertas também dependem das permissões e das políticas de economia de energia do aparelho.

## Verificações recomendadas

1. Permitir notificações para o MedLembrete.
2. Em Android 12 ou superior, permitir alarmes e lembretes (horários exatos), quando o aparelho apresentar essa opção.
3. Conferir se o fabricante não restringiu a execução em segundo plano ou o início automático do aplicativo.
4. Para testar, agendar um lembrete de teste para poucos minutos à frente e repetir com o aparelho bloqueado.

## Comportamento esperado da notificação

- Na tela bloqueada, o Android pode ocultar o conteúdo e mostrar a versão pública: **MedLembrete — Hora do seu medicamento**.
- Ao desbloquear, a notificação de alta prioridade pode aparecer como aviso flutuante (heads-up), com as ações **Tomado** e **Adiar 5 min**.
- A tela completa do alarme é aberta quando a pessoa toca na notificação. Se o aparelho estiver bloqueado, o sistema deve exigir o desbloqueio antes de exibir nome, dosagem e demais dados do medicamento.
- Ao tocar em **Tomado** ou **Adiar 5 min**, o alerta atual é encerrado e a vibração é interrompida.
- Dispensar somente a faixa flutuante (heads-up) não deve concluir nem perder a dose: a notificação permanece na central e o alerta continua ativo.
- Se o usuário remover a notificação da central, a ação de remoção registra a dose como **perdida** e interrompe a vibração.
- No disparo do alarme, o app tenta acender a tela por poucos segundos com um bloqueio de energia temporário e publica um aviso de alta prioridade. O Android e os fabricantes ainda podem limitar esse comportamento em determinados aparelhos ou estados de economia de energia.

## "Pausar atividade do app se não for usado"

Essa opção é controlada pelo Android, não pelo MedLembrete. Quando o sistema hiberna um aplicativo, ele pode revogar permissões, interromper tarefas e cancelar alarmes agendados. O aplicativo não pode desativar essa política por conta própria.

Se o usuário depende dos lembretes, deve abrir as informações do aplicativo nas configurações do Android e desativar **Pausar atividade do app se não for usado** (o nome e o caminho podem variar conforme a versão e o fabricante). Também deve revisar as permissões de notificações e alarmes.

O MedLembrete deve explicar essas limitações de forma clara, sem prometer que os alarmes funcionarão se o próprio sistema suspender o aplicativo.
