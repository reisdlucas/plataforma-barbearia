# Instruções de Execução para Codex

Você recebeu um pacote completo de especificação de uma plataforma web multi-tenant para barbearias.

## Antes de codificar
1. Leia `AGENTS.md` e todos os documentos `01` a `10`.
2. Confirme que entendeu a stack:
   - Java 27;
   - Spring Boot 4.2.0;
   - Angular 22;
   - Node 24 LTS;
   - PostgreSQL 18.7;
   - Flyway 13.13.0;
   - Maven 3.9.16;
   - Docker/Compose.
3. Verifique a compatibilidade real das dependências e registre a árvore de dependências.
4. Identifique conflitos entre especificações. Não reabra regras aprovadas; reporte apenas contradições reais que impeçam execução.
5. Apresente um plano detalhado por etapa e critérios de aceite.

## Implementação
- Desenvolva backend e frontend reais.
- Utilize monólito modular com organização Package by Feature + camadas internas.
- Utilize Angular standalone, Core/Shared/Features e lazy loading.
- Configure PostgreSQL, Flyway e Docker.
- Implemente isolamento multi-tenant no servidor.
- Garanta integridade concorrente de agendamentos no banco.
- Implemente notificações internas e estrutura para provedores externos.
- Preserve auditoria e histórico.
- Não implemente cobrança ou taxa por cancelamento.
- Não crie regra de penalidade financeira para não comparecimento.
- Implemente os fluxos de substituição com aceite explícito do cliente.
- Diferencie não comparecimento do cliente e não atendimento pelo profissional.

## Autonomia e decisões
Pode tomar decisões técnicas de implementação que não alterem regras de negócio: nomes internos, bibliotecas auxiliares compatíveis, padrões de código, estratégia de cache não funcional e organização de testes. Registre decisões relevantes em ADRs.

Não pode alterar sem autorização:
- papéis e permissões;
- regras de agendamento/concorrência;
- ausência de taxas por cancelamento;
- política de aceite de substituição;
- quem pode registrar cada tipo de ocorrência;
- janela de 10 minutos para não atendimento pelo profissional;
- política de preços;
- limites de acesso entre barbearias.

## Entrega
Ao concluir:
- disponibilize comandos de execução;
- documente variáveis de ambiente;
- informe migrations e como aplicá-las;
- apresente resultados reais de testes;
- informe limitações remanescentes;
- garanta que o projeto sobe do zero com Docker Compose.
