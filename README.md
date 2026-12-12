# Plataforma Web de Agendamento e Gestão de Barbearias

**Pacote de especificação para implementação pelo Codex**  
**Versão da documentação:** 1.0  
**Data de referência tecnológica:** 11/12/2026

## 1. Objetivo

Construir uma plataforma web centralizada de agendamento e gestão para múltiplas barbearias (*multi-tenant*). A plataforma terá uma área pública de descoberta, uma experiência de agendamento para clientes e áreas administrativas para o administrador global, gerentes e barbeiros.

Este pacote reúne as decisões funcionais, regras de negócio, arquitetura, modelagem lógica, stack tecnológica, segurança, integrações, testes e plano de implementação aprovados durante o levantamento.

## 2. Como o Codex deve utilizar este pacote

Antes de alterar ou criar código:

1. Leia integralmente `AGENTS.md` e este README.
2. Leia todos os documentos numerados de `01` a `10`.
3. Compare requisitos, regras, arquitetura e modelo de dados para identificar inconsistências.
4. Não reabra decisões expressamente aprovadas neste pacote.
5. Não invente regras de negócio. Quando houver uma lacuna funcional que impeça uma implementação segura, registre-a em `docs/DECISOES_TECNICAS_E_ASSUNCOES.md` e proponha a opção mais conservadora, sem alterar silenciosamente o comportamento aprovado.
6. Apresente um plano de execução por etapas e, em seguida, implemente o sistema de ponta a ponta.
7. Execute build, testes automatizados, validações de migrations e verificações de segurança antes de considerar uma etapa concluída.

## 3. Documentos do pacote

| Arquivo | Conteúdo |
|---|---|
| `AGENTS.md` | Instruções permanentes para o agente Codex no repositório. |
| `01-VISAO-GERAL.md` | Produto, objetivos, escopo e perfis. |
| `02-REQUISITOS-FUNCIONAIS.md` | Funcionalidades por perfil e módulo. |
| `03-REGRAS-DE-NEGOCIO.md` | Regras operacionais e invariantes obrigatórias. |
| `04-MODELAGEM-DE-DADOS.md` | Modelo lógico, entidades, relacionamentos e integridade. |
| `05-ARQUITETURA-BACKEND.md` | Monólito modular, organização híbrida e API. |
| `06-ARQUITETURA-FRONTEND.md` | Angular, Core, Shared, Features e navegação. |
| `07-STACK-TECNOLOGICA.md` | Versões escolhidas e compatibilidade. |
| `08-SEGURANCA-E-INTEGRACOES.md` | Autenticação, autorização, LGPD e serviços externos. |
| `09-PLANO-DE-IMPLEMENTACAO-E-TESTES.md` | Sequência de construção, qualidade e critérios de aceite. |
| `10-OPERACAO-DEPLOY-E-OBSERVABILIDADE.md` | Docker, ambientes, backup, logs e operação. |
| `CODEX-INSTRUCTIONS.md` | Ordem de execução e instruções operacionais resumidas. |

## 4. Stack aprovada

- Backend: Java 27 + Spring Boot 4.2.0 + Maven.
- Frontend: Angular 22 + Node.js 24 LTS.
- Banco: PostgreSQL 18.7.
- Migrations: Flyway 13.13.0.
- Ambiente: Docker e Docker Compose.
- Comunicação: API REST/JSON.

As versões estão detalhadas em `07-STACK-TECNOLOGICA.md`. Java 27 é uma escolha explícita do projeto, embora seja uma versão de ciclo curto e não LTS. Não a substitua por Java 25 sem autorização. Angular 22 é a versão escolhida; no momento de referência está em suporte ativo, não em LTS.

## 5. Princípios obrigatórios

- Multi-tenant com isolamento de dados por barbearia.
- Monólito modular no backend, sem microsserviços na primeira versão.
- Backend como autoridade de regras de negócio; o frontend nunca decide sozinho disponibilidade, permissões ou concorrência.
- Dinheiro em `NUMERIC/DECIMAL`, nunca `float`/`double`.
- Datas e horários persistidos com estratégia consistente de fuso horário.
- Histórico e auditoria preservados.
- Confirmação concorrente protegida transacionalmente no banco.
- Nenhuma cobrança, multa ou taxa decorrente de cancelamento.
- Testes automatizados, inclusive concorrência, isolamento entre barbearias e permissões.

## 6. Resultado esperado

Entregar uma aplicação funcional, executável em ambiente local por Docker Compose, com frontend Angular, backend Spring Boot, PostgreSQL e migrations Flyway, documentação de execução, testes automatizados e dados de demonstração não sensíveis.

O Codex deve entregar código real e testado, não apenas esqueleto, telas estáticas ou documentação adicional.

## Execução local da aplicação

### Pré-requisitos

- Docker Desktop com engine Linux ativo e Docker Compose V2.
- Java 27 para desenvolvimento local do backend (a imagem de build também usa Java 27).
- Node.js 24.24.0, conforme `.nvmrc`.

### Subir os serviços

```bash
Copy-Item .env.example .env
# Revise os valores locais de .env antes de iniciar.
docker compose up --build
```

Frontend: `http://localhost:4200`  
Backend: `http://localhost:8080`  
PostgreSQL: `localhost:5432`

A configuração Compose serve ao desenvolvimento local. Os valores do `.env.example` são fictícios e não podem ser usados em produção. As migrations da etapa atual criam identidade e autenticação; os demais módulos de produto serão adicionados nas etapas seguintes.

### Configuração de autenticação local

O backend usa sessão HTTP com cookie `HttpOnly` e proteção CSRF. Em ambiente local HTTP, mantenha `SESSION_COOKIE_SECURE=false`; use `true` em ambientes HTTPS. Se o frontend for servido em outra origem, informe as origens exatas separadas por vírgula em `CORS_ALLOWED_ORIGINS`; não use `*` porque as sessões usam credenciais.

Gere uma chave aleatória de 32 bytes para proteger segredos TOTP e códigos enviados por e-mail:

```bash
openssl rand -base64 32
```

Copie o resultado para `AUTH_ENCRYPTION_KEY_BASE64` no `.env`. Sem essa chave, o cadastro e a autenticação por MFA ficam indisponíveis. Preserve a chave em um gerenciador de segredos e mantenha cópia protegida: perder a chave impede descriptografar segredos TOTP já cadastrados.

Para criar o primeiro administrador global, informe temporariamente `BOOTSTRAP_ADMIN_NAME`, `BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_PASSWORD`, `BOOTSTRAP_TERMS_VERSION` e `BOOTSTRAP_PRIVACY_VERSION` no `.env` antes de subir o backend. A senha deve cumprir a política inicial de complexidade. O bootstrap só cria a conta quando ainda não há administrador global; se o e-mail já pertencer a outra conta e não houver administrador, a inicialização falha sem elevar a conta. Depois da primeira criação, remova as cinco variáveis do `.env`. Administradores e gerentes precisam configurar MFA no primeiro acesso.

O envio de recuperação de senha, convites, códigos MFA e alertas usa SMTP. Configure `MAIL_HOST`, `MAIL_PORT`, `MAIL_FROM` e, quando aplicável, usuário, senha e STARTTLS. Como o backend roda em container, para alcançar um SMTP instalado no host Windows/macOS, use `host.docker.internal` como `MAIL_HOST`; `localhost` apontaria para o próprio container. O Compose não inclui um servidor SMTP.

As migrations `V1` e `V2` são aplicadas automaticamente pelo Flyway na inicialização. Os testes de integração do backend exigem Docker ativo e executam contra PostgreSQL 18.7 via Testcontainers:

```bash
cd backend
./mvnw -B verify
```

No Windows, execute `mvnw.cmd -B verify`. O backend de autenticação fornece API; a interface de login e os fluxos Angular serão construídos nas etapas de frontend previstas no plano.

### Validações

```bash
cd frontend
npm ci
npm run build
npm test -- --watch=false
npm run lint
npm run format:check

cd ../backend
sh ./mvnw -B verify
```

No Windows, use `mvnw.cmd -B verify`. Backups e restauração serão documentados na etapa operacional; não há ainda um procedimento de produção aprovado.
