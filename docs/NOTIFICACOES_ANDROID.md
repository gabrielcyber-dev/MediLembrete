# Lembretes no Android

O MedLembrete agenda lembretes com o AlarmManager e usa uma notificação de alta prioridade. O cartão do app e o aviso na central de notificações têm ações independentes.

| Ação | Resultado |
| --- | --- |
| Tocar no aviso | Abre o cartão com os dados do medicamento após o desbloqueio. |
| Fechar cartão ou voltar | Silencia o lembrete e deixa o aviso na central. A dose permanece pendente. |
| Remover o aviso da central | Encerra o toque e o cartão e registra a dose como perdida, se ainda estiver pendente. |
| Tomado | Confirma a dose e encerra o cartão e o aviso. |
| Adiar 5 min | Encerra o alerta atual e solicita novo disparo para a mesma dose programada. |
| Marcar como tomada, no Histórico | Atualiza a dose perdida e grava a hora da confirmação, mantendo o horário programado. |

O Android controla o toque da notificação e pode silenciá-lo já na abertura da central. Com a tela bloqueada, o aviso público usa texto genérico. A Activity com nome e dosagem fica atrás do bloqueio do sistema.

Quando o sistema permite a intenção de tela cheia, o app solicita a abertura do cartão e ele fica disponível após o desbloqueio. No Android 14 ou posterior, **Permitir alerta em tela cheia** na tela inicial abre o acesso especial quando indisponível. Se o sistema restringir a abertura automática, toque na notificação para abrir o cartão. A faixa flutuante faz parte da interface do Android e pode expirar sozinha.

## Validar em um aparelho

1. Autorize notificações, alarmes exatos e alertas em tela cheia quando disponíveis. Mantenha o canal **Lembretes de medicamentos** habilitado.
2. Cadastre um medicamento fictício para alguns minutos à frente. Apague a tela, aguarde o lembrete e desbloqueie. Confira que o cartão aparece quando o sistema permite a abertura automática.
3. Toque em **Fechar cartão** e confira que o toque para e o aviso continua na central. Abra-o de novo pela central e dispense o aviso. Confira no Histórico que a dose ficou perdida.
4. Toque em **Marcar como tomada** no Histórico. Confira que o horário programado permaneceu visível e que existe um único registro.
5. Com outro horário, teste **Adiar 5 min** e confirme a dose após o novo aviso. Repita com a tela já desbloqueada.
6. Teste pelo menos um aparelho com Android 14 ou 15 e outro com Android anterior, com a permissão de tela cheia concedida e revogada onde houver essa opção.

O fabricante e as configurações de bateria, notificações e bloqueio podem afetar a entrega. Alarmes podem ser cancelados após forçar a parada ou hibernar o app. Os lembretes recorrentes são restaurados após a reinicialização, enquanto os adiamentos são mantidos pelo agendador até esse reinício.
