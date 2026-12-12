# Instruções para Codex — Plataforma de Barbearias

## Regra principal

Leia o pacote de especificação completo antes de implementar. Os documentos numerados são a fonte de verdade do produto. Este arquivo define como trabalhar no repositório.

## Conduta

1. Não descarte, simplifique ou contradiga regras de negócio aprovadas.
2. Não transforme o projeto em microsserviços: a primeira versão é um monólito modular.
3. Não misture responsabilidades entre controller, service e repository.
4. Não coloque regras de negócio no Angular como única validação.
5. Não exponha dados de uma barbearia a outra.
6. Não armazene senhas, tokens, códigos de recuperação ou segredos em texto puro.
7. Não exclua fisicamente registros históricos relevantes.
8. Não introduza cobranças, taxas ou multas por cancelamento.
9. Não confirme agendamentos sem validar novamente disponibilidade e conflitos dentro de uma transação.
10. Não marque automaticamente um cliente como não comparecido por decurso de tempo.
11. Não use dados pessoais reais em fixtures, logs ou testes.
12. Não atualize versões principais da stack sem justificar e registrar a alteração.

## Processo de trabalho

- Primeiro, apresente um plano de execução baseado em `09-PLANO-DE-IMPLEMENTACAO-E-TESTES.md`.
- Implemente em etapas pequenas e verificáveis.
- Ao final de cada etapa: execute build, testes relevantes e análise estática; informe arquivos alterados, comandos executados, resultados e limitações.
- Se um requisito estiver ambíguo, não invente regra comercial. Registre a ambiguidade e proponha a alternativa mais conservadora.
- Atualize a documentação técnica quando uma decisão de implementação afetar arquitetura, configuração ou operação.
- Não declare testes aprovados se não foram executados.

## Padrões de código

### Backend
- Java 27; Spring Boot 4.2.0; Maven Wrapper.
- Pacotes por funcionalidade, com camadas internas: `controller`, `service`, `repository`, `entity`/`model`, `dto`, `mapper` e `validation`, quando necessários.
- Controllers finos; regras e transações em services/use cases.
- DTOs para entrada e saída; não expor entidades JPA diretamente.
- Bean Validation para validação de payload.
- Tratamento de erros consistente via `@ControllerAdvice`.
- Transações explícitas em operações críticas.
- Testes unitários e de integração.
- Spring Security para autenticação e autorização.

### Frontend
- Angular 22; componentes standalone.
- Estrutura `core/`, `shared/`, `features/`.
- Lazy loading por área funcional.
- Serviços HTTP por funcionalidade; interceptors e guards em `core`.
- Formulários reativos e validação acessível.
- Não confiar em guards para segurança: o backend deve autorizar cada operação.
- Testes de componentes, serviços e fluxos críticos.

### Banco
- PostgreSQL 18.7.
- Flyway 13.13.0; migrations SQL versionadas e imutáveis depois de aplicadas.
- Não usar `ddl-auto=update` em produção.
- Constraints e índices no banco para integridade.
- Dados monetários em `NUMERIC`.
- Chaves estrangeiras e unicidade explícitas.

## Entrega mínima

- `docker-compose.yml` para ambiente local.
- `.env.example` sem segredos.
- Backend e frontend executáveis.
- Migrations Flyway completas.
- Testes automatizados.
- OpenAPI/Swagger para API.
- README de execução e configuração.
- Instruções de backup e restauração.
- Logs sem dados sensíveis.
