# Decisões técnicas e assuntos pendentes

Este documento registra questões identificadas durante a análise e a fundação. Ele não altera as regras de negócio aprovadas.

## Decisões técnicas desta etapa

- Aplicação backend organizada como monólito modular, por funcionalidade e com camadas internas.
- API Spring Boot usa Jackson em UTC e JPA com `ddl-auto: validate`; migrations Flyway controlam o schema.
- Frontend usa Angular standalone, Angular ESLint, Vitest e Prettier.
- Arquivos de execução local usam Docker Compose; `.env.example` contém somente credenciais locais fictícias.
- Testes do backend que dependem do banco usam PostgreSQL 18.7 via Testcontainers, inclusive migrations Flyway.
- A autenticação web usa sessão HTTP em cookie HttpOnly/SameSite=Lax, CSRF ativo, hash SHA-256 do ID da sessão persistido e revogação validada a cada requisição; detalhes em `ADR-001-autenticacao-web.md`.
- Senhas usam Argon2id; segredos TOTP são cifrados com AES-256-GCM e códigos temporários por e-mail são armazenados como HMAC-SHA-256.
- CORS aceita apenas origens explicitamente listadas em `CORS_ALLOWED_ORIGINS`; a lista vazia mantém o backend restrito à origem same-origin.
- O primeiro administrador global pode ser criado uma única vez por variáveis temporárias de bootstrap; consulte o README e remova os valores depois da criação.
- E-mails transacionais de segurança são enviados por SMTP síncrono nesta etapa. Outbox, retentativas e auditoria de entregas continuam planejadas para a etapa 5.

## Pendências que exigem definição conservadora

1. Definir como calcular preço de pedido pendente após redução e restauração do preço antes da decisão.
2. Definir a fonte de verdade do fuso horário da barbearia e fluxo de correção.
3. Definir a representação persistente de pedido de reagendamento versus novo agendamento confirmado.
4. Definir constraints e estratégia para garantir integridade de tenant nas referências entre tabelas.
5. Definir catálogo inicial de motivos de recusa, cancelamento e ocorrências.
6. Definir escopo da contagem de tentativas de login e mitigação de bloqueio abusivo.
7. Definir tratamento de telefones compartilhados no vínculo de cadastro simplificado a conta completa.
8. Definir retenção, RPO/RTO e política de bootstrap/rotação de credenciais para produção.
9. Confirmar a janela exata para registrar não atendimento do profissional; o cenário aprovado indica que a ação fica disponível quando restam exatamente dez minutos.

Esses pontos serão resolvidos na etapa que os exigir, sem ampliar permissões, criar penalidades financeiras ou enfraquecer isolamento/privacidade.
