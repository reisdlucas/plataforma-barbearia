# Decisões técnicas e assuntos pendentes

Este documento registra questões identificadas durante a análise e a fundação. Ele não altera as regras de negócio aprovadas.

## Decisões técnicas desta etapa

- Aplicação backend organizada como monólito modular, por funcionalidade e com camadas internas.
- API Spring Boot usa Jackson em UTC e JPA com `ddl-auto: validate`; migrations Flyway controlam o schema.
- Frontend usa Angular standalone, Angular ESLint, Vitest e Prettier.
- Arquivos de execução local usam Docker Compose; `.env.example` contém somente credenciais locais fictícias.
- A configuração de teste do backend usa H2 apenas para o smoke test de contexto. Testes de banco, migrations e concorrência usarão PostgreSQL real/Testcontainers nas etapas correspondentes.
- A escolha do mecanismo de autenticação web está pendente; não implementar autenticação antes de decidir cookie/sessão ou token/refresh e documentar CSRF/revogação.

## Pendências que exigem definição conservadora

1. Definir autenticação web: cookie HttpOnly/Secure/SameSite ou tokens com refresh e revogação.
2. Definir como calcular preço de pedido pendente após redução e restauração do preço antes da decisão.
3. Definir a fonte de verdade do fuso horário da barbearia e fluxo de correção.
4. Definir a representação persistente de pedido de reagendamento versus novo agendamento confirmado.
5. Definir constraints e estratégia para garantir integridade de tenant nas referências entre tabelas.
6. Definir catálogo inicial de motivos de recusa, cancelamento e ocorrências.
7. Definir escopo da contagem de tentativas de login e mitigação de bloqueio abusivo.
8. Definir tratamento de telefones compartilhados no vínculo de cadastro simplificado a conta completa.
9. Definir retenção, RPO/RTO e bootstrap seguro do primeiro administrador antes de produção.
10. Confirmar a janela exata para registrar não atendimento do profissional; o cenário aprovado indica que a ação fica disponível quando restam exatamente dez minutos.

Esses pontos serão resolvidos na etapa que os exigir, sem ampliar permissões, criar penalidades financeiras ou enfraquecer isolamento/privacidade.
