# 03 — Regras de Negócio e Invariantes

Este documento prevalece sobre interpretações implícitas da interface. As regras devem ser aplicadas no backend e, quando necessário, garantidas também pelo banco.

## 1. Multi-tenant e permissões
1. Administrador global pode atuar em toda a plataforma.
2. Gerente só administra sua barbearia.
3. Barbeiro só acessa sua própria agenda e dados operacionais permitidos.
4. Na V1, cada barbeiro pertence a uma única barbearia.
5. Cliente completo pode relacionar-se com várias barbearias.
6. Cadastro simplificado pertence exclusivamente à barbearia que o criou.
7. Administrador global pode operar como gerente, mas a auditoria deve registrar o administrador real como autor.
8. Inativar gerente ou barbeiro não suspende automaticamente a barbearia.
9. Não permitir transferência de barbeiro entre barbearias na V1.

## 2. Cadastro de barbearia
- Somente administrador global cadastra barbearia.
- Cada novo cadastro cria um novo gerente por convite; não selecionar gerente existente.
- Barbeiro é cadastrado posteriormente pelo gerente.
- Status inicial da barbearia: PENDENTE.
- Após aceite do convite e definição de senha pelo gerente: ATIVA.
- Substituição do gerente responsável encerra vínculo anterior, convida novo gerente e preserva todos os dados/histórico.

## 3. Serviços e preços
- Serviço pertence a uma barbearia.
- Serviço possui nome, descrição opcional, duração, preço em BRL e status.
- Barbeiro deve estar habilitado para todos os serviços selecionados.
- Vários serviços no mesmo atendimento formam um único agendamento; mesmo barbeiro; duração e valor somados.
- O preço no momento da solicitação é preservado, exceto pelas regras de redução abaixo:
  - Aumento após solicitação: não aumenta o preço daquela solicitação.
  - Redução enquanto pendente: aplicar o menor preço vigente.
  - Redução após confirmação: reduzir o valor confirmado e notificar o cliente, preservando histórico do valor anterior.
  - Restaurar preço após promoção: não aumenta agendamento confirmado; para pedidos não confirmados, considerar o preço vigente no momento da decisão/atualização, conforme trilha de preço registrada.
- Alterações de duração não modificam agendamentos já criados.
- Promoções são feitas pela alteração manual do preço do serviço; não há módulo de cupons/promoções.
- Pagamento ocorre diretamente na barbearia. A plataforma não processa dinheiro.

## 4. Funcionamento e disponibilidade
- Gerente define funcionamento da barbearia.
- Gerente administra jornada individual de cada barbeiro, dentro dos limites da barbearia.
- Jornada pode ser integral ou parcial e contempla dias, horários, intervalos e folgas.
- Exceções por data, cadastradas pelo gerente, aplicam-se a todos os barbeiros e prevalecem sobre o horário habitual.
- Barbeiro pode cadastrar bloqueios próprios; gerente pode cadastrar para qualquer barbeiro.
- Bloqueio impede novas solicitações.
- Bloqueio comum não cancela reserva confirmada automaticamente.
- Se ausência/bloqueio conflitar com reservas confirmadas, exibir alerta e listar clientes, serviços e horários. Após confirmação explícita do responsável que cadastrou a ausência, criar bloqueio, cancelar reservas conflitantes, notificar clientes para reagendar e registrar autor/motivo.
- Sem intervalo obrigatório entre atendimentos.
- Sem antecedência mínima; pode ser no mesmo dia/imediato se disponível.
- Antecedência máxima comum: 30 dias.
- Cliente pode ter vários agendamentos futuros na mesma barbearia/dia, desde que horários não conflitem.
- Fuso horário definido por barbearia com base no endereço; aplicar em agenda, notificações e auditoria.

## 5. Solicitação e confirmação
Fluxo:
1. Cliente escolhe barbearia.
2. Seleciona um ou mais serviços.
3. Sistema apresenta barbeiros habilitados para todos os serviços.
4. Cliente escolhe barbeiro.
5. Escolhe data e horário.
6. Sistema calcula duração total e valida jornada, intervalos, folgas, exceções, bloqueios e reservas confirmadas.
7. Cliente revisa serviços, horário e preço.
8. Cliente autentica-se, se ainda não estiver autenticado, e envia.
9. Solicitação nasce `AGUARDANDO_CONFIRMACAO`.
10. Barbeiro ou gerente confirma/recusa.
11. Cliente é notificado.

- Solicitação pendente não bloqueia horário.
- Horário só fica reservado após confirmação.
- Transparência na interface: “Seu horário só estará reservado após a confirmação do barbeiro.”
- Duas solicitações concorrentes para mesmo intervalo podem coexistir pendentes.
- Ao confirmar uma, outras pendentes conflitantes são encerradas como `INDISPONIVEL`.
- Se barbeiro e gerente tentarem confirmar solicitações conflitantes simultaneamente, somente uma transação pode vencer; vence a primeira confirmação efetivada no banco.
- A segunda recebe aviso de horário ocupado.
- Integridade deve ser garantida no backend/banco, não pela velocidade do clique.
- A confirmação deve revalidar a disponibilidade dentro da transação.

## 6. Recusa
- Barbeiro ou gerente pode recusar solicitação pendente.
- Motivo predefinido obrigatório.
- Motivo registrado no histórico e informado ao cliente.
- Se gerente agir em nome do barbeiro, auditoria registra o gerente como autor real.

## 7. Cancelamento — regra global sem taxas
- Cliente, barbeiro ou gerente pode cancelar reserva confirmada.
- Cliente pode cancelar solicitação pendente.
- Cancelamento de reserva confirmada pode ocorrer a qualquer momento, inclusive poucos minutos antes do horário.
- Motivo predefinido obrigatório para cancelamento de reserva confirmada.
- Registrar autor, data/hora, motivo e notificações.
- **Nenhum cancelamento gera taxa, multa, penalidade financeira ou cobrança para cliente, barbeiro, gerente ou barbearia.**
- A regra aplica-se a todos os módulos e relatórios.
- Contabilizar cancelamentos apenas como indicadores operacionais.

## 8. Reagendamento
- Cliente, barbeiro e gerente podem iniciar reagendamento.
- Serviços e barbeiro originais permanecem pré-selecionados.
- Novo pedido é uma solicitação pendente relacionada ao agendamento original.
- Original permanece confirmado até aprovação do novo pedido.
- Aprovado: novo agendamento confirmado; original encerrado como substituído; horário anterior liberado; notificações enviadas.
- Recusado: original permanece confirmado.
- Cliente pode cancelar o pedido de reagendamento antes da aprovação.
- Se aprovado primeiro, não há rollback automático; para voltar, novo pedido de reagendamento, sujeito à disponibilidade.
- Não há limite de quantidade de reagendamentos.

## 9. Substituição de profissional
- Cliente deve aceitar explicitamente a troca antes de ela ser efetivada.
- Substituto deve estar habilitado para todos os serviços e disponível.
- Até aceite do cliente, profissional original permanece associado.
- Recusa do cliente não efetiva a troca; equipe deverá oferecer alternativas por novo reagendamento ou cancelamento sem taxa.
- Registrar profissional original, proposto, decisão, autor e data/hora.

## 10. Não comparecimento e não atendimento — distinção obrigatória
### Cliente não compareceu
- Barbeiro pode registrar diretamente o não comparecimento do cliente.
- Gerente também pode registrar o não comparecimento do cliente.
- Não exigir confirmação posterior do gerente quando o barbeiro fizer o registro.
- Registrar autor, data/hora e motivo, quando aplicável.
- Não detectar automaticamente por relógio.
- Não aplicar taxa automática; política financeira de no-show não foi definida como cobrança e não deve ser criada pelo Codex.

### Profissional não realizou o atendimento
- Somente gerente pode registrar que o profissional não conseguiu realizar o atendimento por atraso/ausência.
- O registro fica disponível quando faltarem 10 minutos para terminar o horário reservado.
- Motivo obrigatório.
- Cliente recebe notificação e pode solicitar novo horário.
- Não enviar alerta automático de atraso do profissional sem registro do gerente.
- Registrar profissional, gerente autor, horário, motivo e agendamento afetado.

Esses eventos devem ter códigos diferentes, não ser confundidos com cancelamento nem gerar taxa.

## 11. Conclusão
- Barbeiro pode concluir atendimento.
- Gerente também pode concluir em nome do barbeiro.
- Registrar autor real, profissional responsável, data/hora, serviços e valores considerados.
- Notificar barbeiro quando gerente concluir em seu nome.
- Somente atendimento efetivamente realizado entra na produtividade/valor gerado.
- Gerente consulta relatórios, mas não altera conclusão já registrada sem fluxo auditado específico.

## 12. Agendamento criado pela equipe
- Barbeiro ou gerente pode criar agendamento em nome do cliente.
- Nasce `CONFIRMADO`, desde que disponibilidade real e todas as regras sejam validadas.
- Reserva imediatamente.
- Registrar autor da criação.
- Cadastro simplificado: somente nome e telefone; exclusivo da barbearia; sem acesso à plataforma.
- Pesquisar clientes existentes por nome/telefone para evitar duplicidade.
- Cliente pode posteriormente criar conta e vincular histórico por código enviado ao telefone cadastrado.
- Outras barbearias não podem localizar nem consultar cadastro simplificado.
- Cancelamento exige motivo predefinido e registra autor/data/hora/motivo.
- Não existem observações internas sobre clientes simplificados na V1.

## 13. Lista de espera
- Vários interesses ativos por cliente, inclusive para diferentes barbearias.
- Interesse inclui barbearia, serviços, barbeiro, período e faixa horária.
- Cliente remove manualmente; não remover automaticamente por expiração.
- Notificar todos os interessados quando horários correspondentes ficarem disponíveis.
- Notificação não reserva horário.
- Cada transição de indisponível para disponível pode notificar novamente, mesmo se já houve notificação anterior.
- Notificação lista todos os horários encontrados na faixa.
- Faixas além de 30 dias só são monitoradas quando entrarem na janela de agendamento.

## 14. Avaliações e moderação
- Cliente avalia somente após atendimento concluído.
- Nota de 1 a 5; comentário opcional.
- Avaliação definitiva para o cliente: não pode editar/excluir.
- Avaliações podem ser públicas na página da barbearia e perfil do barbeiro.
- Não há resposta pública da barbearia na V1.
- Cliente pode denunciar avaliação/conteúdo ou comportamento.
- Administrador global analisa e pode manter ou remover.
- Administrador pode remover conteúdo sem denúncia, com justificativa.
- Conteúdo removido deixa de ser público; histórico é preservado internamente; média é recalculada.
- Sem contestação formal na V1.
- Administrador pode suspender barbearia ou inativar barbeiro preventivamente.

## 15. Notificações
- Notificação interna obrigatória.
- WhatsApp/e-mail opcionais, segundo preferências individuais.
- Histórico permanente; não excluir manual ou automaticamente.
- Acessar notificação marca como lida.
- Indicador de não lidas.
- Clique abre registro relacionado.
- Falha de canal externo: até três tentativas progressivas e registro da falha.
- Não criar chat interno nem mensagens manuais individuais de gerente para cliente.
- Perfil público exibe WhatsApp oficial da barbearia, não telefone pessoal do barbeiro.

## 16. Produtividade
- Não é módulo financeiro.
- Sem caixa, pagamentos, despesas, comissões ou cobrança.
- Barbeiro vê quantidade de serviços realizados por dia/semana/mês, serviços e valor total gerado.
- Gerente vê produtividade individual e comparativa.
- Somente realizados contam em quantidade/valor gerado.
- Exibir confirmados não realizados e motivos.
- Cancelamentos aparecem como contagem operacional, sem valores financeiros associados.

## 17. Exclusão e retenção
- Solicitação de exclusão de conta exige confirmação.
- Prazo de 7 dias para cancelar solicitação.
- Status `EXCLUSAO_PENDENTE`.
- Após prazo, anonimizar dados pessoais necessários, preservar histórico exigido e bloquear acesso.
- Notificar ao solicitar, antes da conclusão e após conclusão.
- Não apagar dados necessários à auditoria/obrigações legais; aplicar minimização e anonimização.

## 18. Suporte
- Chamados são visíveis ao autor e administradores globais.
- Gerente não vê chamados de barbeiros ou clientes.
- Prioridade definida por administrador.
- Chamado aguardando reteste permanece aberto indefinidamente.
- Chamado encerrado não reabre; recorrência gera novo chamado referenciando o anterior.
- Anexos: até 10 MB cada, até 5 por mensagem, apenas formatos permitidos.
