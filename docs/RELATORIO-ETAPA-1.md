# Relatório da etapa 1 — Banco e identidade

## Escopo entregue

- Migrations Flyway para contas, credenciais, papéis, contatos, sessões, convites, MFA, códigos de recuperação, histórico de senha, aceite de termos e desafios de verificação.
- Cadastro e login, bloqueio após três tentativas consecutivas, expiração e alteração de senha, recuperação por token de uso único, convites, logout e gerenciamento de sessões.
- MFA obrigatório para administrador global e gerente por TOTP ou e-mail verificado; MFA opcional pode ser ativado por cliente ou barbeiro autenticado.
- Hash de senhas com Argon2, segredos TOTP cifrados com AES-256-GCM, tokens/códigos não armazenados em texto puro e CSRF ativo.
- Cookie de sessão sem expiração por inatividade, revogação do registro da sessão corrente, autorização para senha expirada, CORS por origens explícitas e mensagens de erro HTTP padronizadas.
- Bootstrap opcional e único do primeiro administrador, configurável sem credenciais padrão.
- Configuração de SMTP, ambiente Compose, README e ADR atualizados.

## Verificações executadas

| Comando | Resultado |
|---|---|
| `mvnw.cmd verify` executado em `backend` com `JAVA_HOME` em Java 27 | Build concluído; 9 testes aprovados; 0 falhas; 0 erros; Checkstyle sem violações. |
| Flyway/Testcontainers | 2 migrations aplicadas a PostgreSQL 18.7 limpo. |
| `docker compose config --quiet` | Configuração Compose válida. |
| `git diff --check` | Sem erros de whitespace; apenas avisos do Git sobre conversão LF/CRLF no Windows. |

Os testes exercitam cadastro/login, sessões sem expiração e logout individual, bloqueio e alerta, senha expirada, MFA TOTP e e-mail, códigos de recuperação de uso único, persistência de tentativas MFA, convites, recuperação de senha e revogação de sessões, MFA opcional e formato seguro das respostas de validação.

## Limites conhecidos e trabalho posterior

- A interface de login e os fluxos Angular ainda não foram implementados; o frontend está previsto nas etapas correspondentes do plano.
- O domínio e as associações de barbearias ainda não existem. Isolamento de dados e autorização por tenant serão implementados e testados na etapa 2, antes de existir qualquer API de dados da barbearia.
- O SMTP é síncrono e não há servidor de e-mail no Compose. Outbox, retentativas e auditoria de entregas permanecem na etapa 5.
- O limitador de requisições é em memória e adequado apenas à instância única da primeira versão; não coordena múltiplas instâncias.
- Não há documentação OpenAPI nesta etapa; deve ser incluída na entrega de API prevista pelo projeto.
- A interface Angular não foi validada nesta etapa. O ambiente disponível usa Node 26.15.0, enquanto o projeto exige Node 24.24.0.

## Próxima etapa

Etapa 2: cadastro global de barbearias, bootstrap de gerente por convite, membros, permissões por barbearia, barbeiros e configuração pública, com testes explícitos de isolamento entre tenants.
