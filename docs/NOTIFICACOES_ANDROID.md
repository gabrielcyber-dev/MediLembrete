# Lembretes no Android

Ao salvar um medicamento, o MedLembrete registra o próximo disparo no AlarmManager antes de concluir o cadastro. Quando alarmes exatos estão autorizados, o Android recebe um alarme pontual visível no sistema. Sem essa autorização, o app agenda um aviso aproximado e pode haver atraso.

## O que acontece no disparo

O Android pode mostrar um aviso superior com **Marcar como tomado** e **Adiar 5 min**. Tocar no aviso abre os detalhes em tela cheia. Quando o aparelho está bloqueado, o aviso público usa texto genérico e o sistema pode pedir o desbloqueio para executar as ações.

| Ação | Resultado |
| --- | --- |
| O aviso superior some | O lembrete permanece na central enquanto o Android mantiver a notificação. |
| Abrir a central de notificações | O Android pode interromper o toque repetitivo. A vibração é tratada separadamente e respeita as preferências do canal e do sistema. |
| Marcar como tomado | Encerra o alerta e confirma a dose no horário programado original. |
| Adiar 5 min | Encerra o alerta atual e agenda outro disparo para a mesma dose. |
| Remover a notificação | Encerra o alerta e registra como perdida uma dose ainda pendente. |
| Marcar como tomada no Histórico | Atualiza a mesma dose perdida e registra a hora da confirmação. |

O sistema controla a duração do aviso superior, sua exibição no bloqueio e o efeito do gesto de dispensar. Em alguns aparelhos, deslizar para o lado no aviso superior já remove a notificação. Som e vibração também dependem do canal, do volume, do modo Não Perturbe e das políticas do fabricante.

## Reproduzir o teste de dois minutos

1. Na tela inicial, use **Permitir alarmes exatos** e **Configurar notificações** se aparecerem. Confira também som, vibração, avisos flutuantes e notificações no bloqueio para o canal **Lembretes de medicamentos**.
2. Cadastre um medicamento fictício para dali a dois minutos. Aguarde a confirmação do cadastro.
3. Remova o app dos recentes e fique em outro app até o horário. Depois repita com a tela bloqueada.
4. No aviso, confira os dois botões. Abra a central e verifique o som e a vibração. Limpe a notificação e recupere a dose no Histórico. Em outro disparo, teste o adiamento e confirme uma única dose.
5. Se o aviso faltar, colete o agendamento e os logs durante o teste.

```bash
adb shell dumpsys alarm | grep -i -C 3 medilembrete
adb logcat -s AgendadorNotificacoes MedLembreteAlarm VibracaoLembretes BootReceiver
```

Remover dos recentes é uma operação distinta de **Forçar parada** nas configurações. Após forçar a parada, o Android pode cancelar alarmes. Os disparos recorrentes são restaurados após reiniciar o aparelho.
