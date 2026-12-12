# 10 — Operação, Deploy e Observabilidade

## 1. Ambientes
Manter configurações separadas para:
- local/desenvolvimento;
- teste automatizado;
- homologação;
- produção.

Segredos nunca devem ser versionados. Incluir `.env.example` apenas com nomes e valores fictícios.

## 2. Docker
Criar Docker Compose para desenvolvimento com:
- PostgreSQL 18.7;
- backend Spring Boot;
- frontend Angular (servidor de desenvolvimento no perfil local; build estático para deploy);
- serviço opcional de armazenamento local compatível com S3 para desenvolvimento, se necessário.

Usar volumes persistentes para PostgreSQL. Healthchecks e dependências de inicialização devem evitar que a aplicação tente conectar antes do banco estar pronto.

## 3. Configuração
- Configuração por variáveis de ambiente.
- Perfis Spring por ambiente.
- CORS por lista explícita de origens.
- Timezone do banco e aplicação documentados; instantes persistidos em UTC.
- Não usar credenciais padrão em produção.
- Não expor console administrativo do banco publicamente.

## 4. Backup e restauração
- Backup automático diário do PostgreSQL.
- Retenção mínima de 30 dias.
- Armazenar cópia criptografada em ambiente/conta/infraestrutura separada da principal para reduzir risco de perda conjunta.
- Documentar procedimento de restauração e testar restauração periodicamente.
- Backups devem incluir banco e metadados necessários; arquivos enviados precisam de política própria de backup.
- Definir RPO/RTO no planejamento operacional antes de produção; não presumir valores sem validação.
- Registrar sucesso/falha dos jobs de backup e alertar responsáveis.

## 5. Logs e métricas
- Logs estruturados com timestamp UTC, nível, serviço, correlation ID e contexto técnico.
- Não registrar senha, token, código MFA, dados completos de cartão (não há pagamento), documentos pessoais completos ou conteúdo privado de mensagens sem necessidade.
- Métricas de saúde, latência, erros, pool de conexões, filas/outbox, notificações e jobs.
- Health endpoints protegidos conforme ambiente.
- Alertas para falhas de backup, erros de integração, fila parada e indisponibilidade.

## 6. Deploy
- Pipeline CI para build, testes, análise estática e verificação de dependências.
- Pipeline CD com aprovação para produção.
- Imagens Docker versionadas; preferir digest em produção.
- Migrations Flyway executadas de forma controlada antes da aplicação compatível.
- Estratégia de rollback documentada; não tentar desfazer migration destrutiva automaticamente.
- Publicar frontend por HTTPS e backend em rede privada quando possível.

## 7. Segurança operacional
- HTTPS obrigatório.
- Gestão de segredos em secret manager/variáveis protegidas.
- Atualização de dependências e imagens com rotina de vulnerabilidades.
- Limitar permissões de banco ao necessário.
- Restringir acesso a arquivos e exports.
- Política de retenção de logs e backups alinhada à LGPD.
