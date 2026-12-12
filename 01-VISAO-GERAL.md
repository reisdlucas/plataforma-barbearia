# 01 — Visão Geral do Produto

## 1. Produto

Plataforma web multi-tenant para descoberta, agendamento e gestão de barbearias. Um único sistema atende vários estabelecimentos, mantendo dados e operações isolados por barbearia.

## 2. Objetivos

- Permitir que clientes encontrem barbearias, consultem profissionais/serviços e solicitem horários.
- Dar aos gerentes ferramentas administrativas para operar a barbearia.
- Dar aos barbeiros uma agenda operacional simples.
- Permitir ao administrador global gerir a plataforma e todos os estabelecimentos.
- Fornecer indicadores de produtividade, sem operar pagamentos ou caixa na primeira versão.

## 3. Perfis

### Administrador global
Dono/operador da plataforma. Cadastra barbearias, gerentes e administradores globais; administra usuários, configurações globais, denúncias, suporte, manutenção e auditoria. Pode acessar uma barbearia com permissões administrativas, mantendo o próprio usuário como autor auditável.

### Gerente
Responsável administrativo por uma barbearia. Gerencia cadastro local, profissionais, serviços, jornada, bloqueios, agenda, solicitações, relatórios e comunicados. Na primeira versão não atende clientes nem possui agenda de barbeiro.

### Barbeiro
Profissional vinculado a uma única barbearia na V1. Consulta a própria agenda, decide solicitações, cancela reservas, registra não comparecimento de cliente, conclui atendimentos e consulta produtividade e avaliações próprias.

### Cliente
Usuário final com cadastro livre. Descobre barbearias, escolhe serviços/profissionais/horários, solicita agendamentos, acompanha notificações, cancela, solicita reagendamento, mantém favoritos e avalia atendimentos concluídos.

### Visitante
Pode consultar páginas públicas sem login. Para concluir solicitação de agendamento, favoritar ou acessar área pessoal, deve autenticar-se.

## 4. Escopo da primeira versão

Inclui:
- Cadastro e gestão de múltiplas barbearias.
- Autenticação e autorização por perfil.
- Catálogo público de barbearias, barbeiros e serviços.
- Agenda, disponibilidade, bloqueios e exceções.
- Solicitações, confirmações, recusas, cancelamentos e reagendamentos.
- Cadastro simplificado de clientes pela equipe.
- Notificações internas e integração opcional com e-mail/WhatsApp.
- Produtividade e relatórios básicos.
- Avaliações, denúncias e moderação.
- Suporte, LGPD, auditoria, manutenção e backup.

Não inclui:
- Gateway de pagamento, cobrança ou checkout.
- Caixa, contas a pagar/receber, despesas ou comissões.
- Pagamento via Pix/cartão dentro da plataforma.
- Chat interno.
- Cupons ou módulo próprio de promoções.
- Transferência de barbeiros entre barbearias na V1.
- Agenda própria de atendimento do gerente na V1.

## 5. Modelo comercial e pagamentos

O proprietário contrata diretamente com o administrador global. Somente o administrador global cadastra uma barbearia na plataforma e cria o gerente responsável.

Pagamentos dos serviços ocorrem diretamente na barbearia, fora da plataforma. A plataforma apresenta preços informativos e valores gerados pelos atendimentos concluídos para relatórios de produtividade.

**Cancelamentos nunca geram taxa, multa ou cobrança para cliente, barbeiro, gerente ou barbearia.**

## 6. Princípios de produto

- Experiência responsiva para desktop e dispositivos móveis.
- Acessibilidade e mensagens claras.
- Isolamento rigoroso entre barbearias.
- Transparência: solicitação pendente não significa horário reservado.
- Histórico preservado.
- Nenhuma ação financeira decorrente de cancelamento.
- O cliente deve aceitar substituição de profissional antes de ela ser efetivada.
