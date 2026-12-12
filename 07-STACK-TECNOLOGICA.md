# 07 — Stack Tecnológica e Compatibilidade

**Data de verificação:** 11/12/2026.  
As versões abaixo refletem as escolhas do projeto e as informações oficiais consultadas nesta data.

## 1. Matriz escolhida

| Componente | Versão escolhida | Observação |
|---|---:|---|
| Java JDK | **27** | Escolha explícita do projeto; versão de ciclo curto, não LTS. |
| Spring Boot | **4.2.0** | Documentação oficial declara compatibilidade até Java 27. |
| Angular | **22.x** | Versão escolhida; suporte ativo, não LTS nesta data. |
| Node.js | **24 LTS** | Usar no mínimo 24.15.0 para Angular 22. |
| PostgreSQL | **18.7** | Versão minor escolhida; atualizar para patch de segurança da linha 18 quando apropriado, sem mudar major. |
| Flyway | **13.13.0** | Versão escolhida; suporta PostgreSQL 18. |
| Maven | **3.9.16** | Wrapper do projeto deve fixar versão. |
| Docker | Stable | Fixar versões das imagens de containers por tag estável e, em produção, preferir digest. |
| Docker Compose | Plugin Compose V2 | Incluir arquivo de composição versionado. |

## 2. Compatibilidade verificada
- Spring Boot 4.2.0 requer Java 17 ou superior e declara compatibilidade até Java 27.
- Angular 22 aceita Node.js nas linhas 22.22.3+, 24.15.0+ ou 26.x; o projeto escolheu Node 24 LTS.
- Angular 22 requer TypeScript >=6.0.0 e <6.1.0 e RxJS 6.5.3 ou 7.4.0 conforme matriz oficial.
- Flyway 13.13.0 suporta PostgreSQL 18 e Java 17+.
- Maven 3.9.16 pode executar com JDK 8+, portanto não conflita com Java 27.
- Frontend Angular e backend Java comunicam-se por HTTP/REST; não precisam usar a mesma runtime.

## 3. Observações importantes
### Java 27
Java 27 foi escolhido explicitamente, apesar de não ser LTS. O ciclo de releases Java é semestral; o projeto deverá prever atualização periódica do JDK. Não substituir silenciosamente por Java 25.

### Angular 22
Angular 22 está em suporte ativo e tem janela de suporte LTS posterior. O pacote escolhe Angular 22 por ser a versão solicitada, não por ser LTS.

### Flyway e Spring Boot
Spring Boot gerencia versões de dependências por BOM. A versão gerenciada de Flyway pelo Spring Boot pode não ser 13.13.0. Fixar explicitamente a versão do Flyway 13.13.0 e incluir os módulos necessários para PostgreSQL, validando o plugin Maven e a integração Spring Boot 4.2. Não fazer override indiscriminado de outras dependências gerenciadas.

### PostgreSQL 18.7
A linha PostgreSQL 18 é suportada. A versão 18.7 é a minor consultada na data de referência. Para produção, usar a atualização corretiva mais recente da linha 18 disponível no momento do deploy, registrando a versão efetivamente implantada.

## 4. Arquivos de pinagem
O Codex deverá criar e manter:
- `pom.xml` com Java 27, Spring Boot 4.2.0 e Flyway 13.13.0 fixados.
- Maven Wrapper com Maven 3.9.16.
- `package.json` com Angular 22 e dependências compatíveis fixadas por lockfile.
- `.nvmrc` ou equivalente com Node 24.
- `docker-compose.yml` com PostgreSQL 18.7 e imagens fixadas.
- Lockfiles versionados.

Não usar `latest` em dependências ou imagens de produção.

## 5. Referências oficiais
- Spring Boot system requirements: https://docs.spring.io/spring-boot/system-requirements.html
- Angular releases: https://angular.dev/reference/releases
- Angular version compatibility: https://angular.dev/reference/versions
- Node.js releases: https://nodejs.org/en/about/previous-releases
- PostgreSQL versioning: https://www.postgresql.org/support/versioning/
- Flyway supported databases: https://documentation.red-gate.com/flyway/getting-started-with-flyway/system-requirements/supported-databases-and-versions
- Flyway 13.13.0 release notes: https://documentation.red-gate.com/fd/release-notes-for-flyway-engine-179732572
- Maven releases: https://maven.apache.org/docs/history

## 6. Regra de atualização
Atualizações de patch/minor dentro das linhas escolhidas podem ser propostas para correções de segurança e bugs, mas devem passar por build e testes. Mudanças major ou substituição de Java/Angular exigem decisão explícita do responsável pelo produto.
