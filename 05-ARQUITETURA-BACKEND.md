# 05 — Arquitetura do Backend

## 1. Estilo arquitetural
**Monólito Modular com organização híbrida Package by Feature + Layered Architecture.**

Uma única aplicação Spring Boot, implantável como unidade, separada em módulos de negócio. Dentro de cada módulo, classes são agrupadas por camada técnica. Não iniciar com microsserviços.

## 2. Estrutura sugerida

```text
backend/
  src/main/java/br/com/plataforma/barbearias/
    PlataformaBarbeariasApplication.java
    config/
    common/
      exception/
      security/
      web/
      audit/
      validation/
    usuarios/
      controller/
      service/
      repository/
      entity/
      dto/
      mapper/
    autenticacao/
      controller/
      service/
      repository/
      entity/
      dto/
    barbearias/
      controller/
      service/
      repository/
      entity/
      dto/
    clientes/
    profissionais/
    servicos/
    agenda/
    agendamentos/
    notificacoes/
    avaliacoes/
    relatorios/
    suporte/
    privacidade/
    administracao/
  src/main/resources/
    db/migration/
    application.yml
    application-local.yml
    application-test.yml
```

Os módulos `clientes`, `profissionais`, `servicos`, `agenda` e `agendamentos` devem manter limites claros. Dependências entre módulos devem ocorrer por interfaces/serviços públicos do módulo, não por acesso indiscriminado a repositories internos.

## 3. Camadas
- `controller`: endpoints HTTP, autenticação contextual e validação de entrada; sem regra de negócio.
- `service`: casos de uso, regras, autorização contextual e transações.
- `repository`: persistência e consultas.
- `entity`: modelo persistente.
- `dto`: contratos de entrada/saída.
- `mapper`: conversão entre entidades e DTOs.
- `validation`: validadores especializados.

Não expor entidades JPA diretamente pela API.

## 4. API
- API REST versionada, prefixo `/api/v1`.
- JSON UTF-8.
- OpenAPI/Swagger.
- Paginação e filtros padronizados.
- Respostas de erro consistentes (Problem Details/RFC 9457, quando adequado).
- Datas ISO-8601 com offset; o backend normaliza para UTC e apresenta no timezone da barbearia.
- Idempotência para operações sensíveis quando necessário (ex.: criação de agendamento por retry).
- Correlation ID em requisições.

## 5. Segurança
- Spring Security.
- Autenticação segura por sessão/cookie HttpOnly Secure SameSite ou tokens com estratégia de refresh e revogação; escolher uma única abordagem documentada, considerando frontend web first-party e proteção CSRF.
- Autorização no servidor em todo endpoint e consulta.
- Contexto de tenant obrigatório para operação local.
- MFA obrigatório para administrador global e gerente.
- Rate limiting para login, recuperação e endpoints sensíveis.
- Não confiar em IDs enviados pelo cliente para definir barbearia ou proprietário.

## 6. Persistência
- Spring Data JPA/Hibernate.
- PostgreSQL 18.7.
- Flyway 13.13.0.
- Desabilitar `ddl-auto=update` em produção; schema controlado por migrations.
- Transações em serviços.
- `NUMERIC` para dinheiro.
- Consultas sempre filtradas por tenant quando aplicável.

## 7. Concorrência de agendamentos
A confirmação deve:
1. Abrir transação.
2. Bloquear/revalidar o recurso profissional e intervalo.
3. Consultar conflitos confirmados e reservas ativas.
4. Aplicar a confirmação somente se não houver conflito.
5. Atualizar solicitações conflitantes para `INDISPONIVEL`.
6. Gravar eventos e notificações na mesma transação lógica (preferir transactional outbox para publicação externa).
7. Garantir que duas confirmações simultâneas não produzam duas reservas conflitantes.

Avaliar constraint PostgreSQL de exclusão de ranges para reforço final de integridade. O teste concorrente deve executar confirmações paralelas reais.

## 8. Notificações e consistência
Usar padrão transactional outbox para que a transação de negócio e o evento de notificação não se percam entre banco e provedor externo. Tentativas externas devem ser assíncronas, limitadas a três, com backoff progressivo e logs sanitizados.

## 9. Auditoria
Serviço comum de auditoria append-only. Cada operação administrativa ou operacional relevante registra o ator real, mesmo quando atua em nome de outro perfil. Não permitir edição de eventos de auditoria pela API normal.

## 10. Testes
- JUnit 5.
- Spring Boot Test.
- Testcontainers para PostgreSQL real.
- Testes de autorização e tenant.
- Testes transacionais/concor­rentes.
- Testes de migrations Flyway.
- Testes de contrato da API.
