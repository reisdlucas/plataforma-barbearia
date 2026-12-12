# 06 — Arquitetura do Frontend

## 1. Stack
- Angular 22.
- TypeScript na versão compatível exigida pelo Angular 22.
- Node.js 24 LTS, mínimo compatível Angular 22: 24.15.0.
- Standalone Components.
- Lazy Loading.
- Rotas Angular.
- API REST/JSON do backend.

## 2. Organização
Feature-based Architecture, com áreas globais `core`, `shared` e `features`.

```text
frontend/
  src/
    app/
      core/
        auth/
        guards/
        interceptors/
        layout/
        services/
        models/
      shared/
        components/
        directives/
        pipes/
        validators/
      features/
        public/
          home/
          search/
          barbershop-profile/
          professional-profile/
        authentication/
        customer/
          dashboard/
          appointments/
          favorites/
          waiting-list/
          reviews/
          account/
        admin/
          dashboard/
          barbershops/
          users/
          customers/
          moderation/
          audit/
          settings/
          maintenance/
        manager/
          dashboard/
          professionals/
          services/
          schedule/
          appointments/
          reports/
          announcements/
        barber/
          dashboard/
          calendar/
          requests/
          appointments/
          productivity/
          reviews/
        support/
      app.routes.ts
      app.config.ts
```

## 3. Core
Responsável por:
- Autenticação e estado de sessão.
- Guards de navegação.
- HTTP interceptors (token/cookies, correlation ID, tratamento comum de erros).
- Layouts principais.
- Serviços globais.
- Configuração e internacionalização.

## 4. Shared
Componentes reutilizáveis sem regra de negócio específica:
- Campos, botões, modais, tabelas, paginação.
- Calendário e seletores de data/hora reutilizáveis.
- Pipes, diretivas e validadores.
- Componentes de feedback e acessibilidade.

## 5. Features
Cada feature contém suas páginas, componentes, serviços HTTP, modelos, formulários e rotas próprias. Carregar áreas sob demanda com lazy loading. Evitar módulos globais gigantes.

## 6. Navegação por perfil
- Login único; após autenticação, redirecionar pelo perfil.
- Área pública sem login.
- Cliente: início, busca, perfil, agendamentos, favoritos, lista de espera, avaliações, conta e suporte.
- Barbeiro: calendário, solicitações pendentes, detalhes de agendamento, produtividade, avaliações e perfil.
- Gerente: dashboard, agenda geral, barbeiros, serviços, jornada, bloqueios, solicitações, relatórios, comunicados e configurações.
- Administrador global: dashboard, barbearias, usuários, clientes, moderação, auditoria, configurações, suporte e manutenção.

## 7. Regras de UX
- Responsivo para desktop, tablet e celular.
- Acessibilidade por teclado, foco, contraste e leitores de tela.
- Calendário de barbeiro em visualização diária, semanal e mensal.
- Calendário mostra confirmados; pendentes em lista/contador separado.
- Uma solicitação nova pode abrir modal individual; fechar modal não altera status.
- Modal de agendamento mostra cliente, serviços, data, hora, duração, preço, status e ações válidas.
- Mostrar claramente que solicitação só reserva após confirmação.
- Estados de carregamento, vazio, erro e sucesso.
- Não depender apenas de cor para comunicar estado.
- Confirmação explícita para operações irreversíveis/sensíveis.
- Motivos predefinidos em recusas e cancelamentos.

## 8. Estado e dados
- Serviços HTTP por feature.
- Tipagem forte de DTOs.
- Não replicar regras críticas do backend como fonte de verdade.
- Guards melhoram navegação, mas não substituem autorização do servidor.
- Evitar armazenar tokens sensíveis em localStorage.
- Tratamento centralizado de erros e expiração de sessão.

## 9. Testes
- Testes de componentes e serviços.
- Testes de rotas/guards.
- Testes E2E dos fluxos principais.
- Testes de acessibilidade nos fluxos críticos.
