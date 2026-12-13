# Plataforma de Agendamento para Barbearias

Plataforma web para descoberta, agendamento e gestão de múltiplas barbearias. O produto prevê uma área pública para clientes e áreas administrativas para a gestão da plataforma, das barbearias e das equipes.

## Estado do projeto

O projeto está em desenvolvimento. A fundação do backend inclui o banco de identidade, autenticação, sessões, recuperação de senha, convites e MFA. A interface Angular ainda está no esqueleto inicial; os fluxos de agendamento e gestão de barbearias serão implementados nas próximas entregas.

## Tecnologias

- Backend: Java 27, Spring Boot 4.2.0 e Maven.
- Frontend: Angular 22 e Node.js 24.24.0.
- Banco de dados: PostgreSQL 18.7.
- Migrations: Flyway 13.13.0.
- Ambiente local: Docker Compose.
- API: REST com JSON.

## Executar localmente

### Pré-requisitos

- Docker Desktop com Docker Compose V2.
- Java 27 para executar comandos Maven localmente.
- Node.js 24.24.0 para desenvolvimento do frontend.

### Subir a aplicação

Na raiz do repositório, copie o arquivo de exemplo e inicie os serviços:

```bash
cp .env.example .env
docker compose up --build
```

No PowerShell, use `Copy-Item .env.example .env` no lugar de `cp`.

Após a inicialização, os serviços ficam disponíveis em:

- Frontend: <http://localhost:4200>
- Backend: <http://localhost:8080>
- PostgreSQL: `localhost:5432`

O Flyway aplica as migrations na inicialização do backend. Os valores do `.env.example` são destinados apenas ao ambiente local e não devem ser usados em produção.

### Configurar autenticação e e-mail

Para usar MFA, gere uma chave aleatória de 32 bytes e configure `AUTH_ENCRYPTION_KEY_BASE64` no `.env`:

```bash
openssl rand -base64 32
```

Para criar o primeiro administrador global, preencha temporariamente estas variáveis no `.env` antes de iniciar o backend:

- `BOOTSTRAP_ADMIN_NAME`
- `BOOTSTRAP_ADMIN_EMAIL`
- `BOOTSTRAP_ADMIN_PASSWORD`
- `BOOTSTRAP_TERMS_VERSION`
- `BOOTSTRAP_PRIVACY_VERSION`

O bootstrap cria o administrador somente quando ainda não existe um. Remova as cinco variáveis depois da criação. Administradores globais e gerentes configuram MFA no primeiro acesso.

O envio de mensagens de recuperação, convites e segurança requer um servidor SMTP. Configure `MAIL_HOST`, `MAIL_PORT`, `MAIL_FROM` e as credenciais necessárias. Para acessar um SMTP executado no computador host a partir do container, use `host.docker.internal` como host. O Compose não inicia um servidor de e-mail.

Em desenvolvimento HTTP, mantenha `SESSION_COOKIE_SECURE=false`. Em ambientes HTTPS, configure `SESSION_COOKIE_SECURE=true`. Se frontend e backend forem servidos em origens diferentes, liste as origens permitidas em `CORS_ALLOWED_ORIGINS`, separadas por vírgulas.

## Desenvolvimento e validações

### Backend

Os testes de integração usam Testcontainers e precisam do Docker ativo. Execute em `backend`:

```bash
./mvnw -B verify
```

No Windows, use `mvnw.cmd -B verify`.

O `verify` também gera o relatório de cobertura JaCoCo em `backend/target/site/jacoco/index.html`.

### Frontend

Execute em `frontend` com Node.js 24.24.0:

```bash
npm ci
npm run build
npm test -- --watch=false
npm run lint
npm run format:check
```

## Documentação do produto

- [Visão geral](01-VISAO-GERAL.md)
- [Requisitos funcionais](02-REQUISITOS-FUNCIONAIS.md)
- [Regras de negócio](03-REGRAS-DE-NEGOCIO.md)
- [Modelagem de dados](04-MODELAGEM-DE-DADOS.md)
- [Arquitetura do backend](05-ARQUITETURA-BACKEND.md)
- [Arquitetura do frontend](06-ARQUITETURA-FRONTEND.md)
- [Stack tecnológica](07-STACK-TECNOLOGICA.md)
- [Segurança e integrações](08-SEGURANCA-E-INTEGRACOES.md)
- [Operação e observabilidade](10-OPERACAO-DEPLOY-E-OBSERVABILIDADE.md)
