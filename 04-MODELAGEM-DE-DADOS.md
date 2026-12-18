# 04 — Modelagem Lógica de Dados

## 1. Diretrizes
- PostgreSQL 18.7.
- Identificadores UUID como padrão para entidades expostas em APIs; sequências internas são aceitáveis apenas quando justificadas.
- `created_at`, `updated_at`, `created_by` e `updated_by` conforme aplicável.
- Instantes persistidos em UTC (`TIMESTAMPTZ`); converter para fuso da barbearia na apresentação.
- Valores monetários `NUMERIC(12,2)` ou precisão maior justificada.
- Duração em minutos inteiros.
- Chaves estrangeiras, constraints, índices e unicidade no banco.
- Soft delete/inativação quando houver histórico; não excluir fisicamente registros históricos.
- Tenant/barbearia deve estar explícito em entidades operacionais e validado em toda consulta.

## 2. Usuários e identidade
Entidades sugeridas:
- `users`: identidade principal (nome, e-mail normalizado, telefone, status, timestamps).
- `user_credentials`: hash de senha, data de troca, contador de falhas, bloqueio até.
- `roles`: ADMIN_GLOBAL, GERENTE, BARBEIRO, CLIENTE.
- `user_roles`: papéis globais.
- `user_contacts`: contatos verificados e preferências de contato.
- `user_sessions`: sessões/dispositivos e revogação.
- `mfa_methods`: métodos TOTP/e-mail configurados.
- `recovery_codes`: hashes dos códigos de recuperação, uso único.
- `password_history`: hashes anteriores para impedir reutilização.
- `user_terms_acceptances`: versão e instante de aceite.

E-mail deve ser único quando utilizado como credencial de login. CPF deve ser protegido e ter unicidade conforme regra de cadastro aplicável. Nunca armazenar senha ou código em texto puro.

## 3. Barbearias e vínculos
- `barbershops`: dados cadastrais, CNPJ opcional, contatos, endereço, timezone, status, dados públicos.
- `barbershop_memberships`: vínculo de gerente/barbeiro com barbearia, papel local, status, início/fim.
- Administrador global não depende de vínculo local para acesso global.
- Um barbeiro pode ter somente um vínculo ativo com barbearia na V1.
- Um gerente pode ter vínculo com uma barbearia por padrão; a administração global pode substituir gerente.
- `barbershop_settings`: parâmetros locais quando aplicável.
- `barbershop_opening_hours`: funcionamento habitual.
- `barbershop_date_exceptions`: feriados, fechamento, expediente reduzido/especial, aplicáveis a todos os barbeiros.

## 4. Clientes
- `customers`: identidade de cliente ligada a `users` quando cadastro completo.
- `barbershop_customer_records`: registro local de cliente por barbearia; nome/telefone/e-mail, tipo COMPLETO ou SIMPLIFICADO, usuário associado opcional, status.
- Cadastro simplificado sempre possui `barbershop_id` e não pode ser pesquisado por outra barbearia.
- `customer_account_link_tokens`: tokens de vinculação, armazenados com hash, expiração e uso único.
- Não duplicar informações pessoais sem necessidade; documentar fonte de verdade para contatos.
- A anonimização de conta deve preservar relações e histórico operacional necessário.

## 5. Profissionais e serviços
- `barbershop_professionals`: vínculo profissional/barbearia, dados públicos, biografia, foto, status.
- `services`: catálogo de serviços por barbearia, nome, descrição, duração padrão, preço atual, status.
- `professional_services`: N:N entre profissional e serviço, com duração/preço específico opcionais quando a regra local exigir.
- `professional_working_hours`: jornada semanal por profissional.
- `professional_working_breaks`: intervalos da jornada.
- `professional_absences`: ausências e bloqueios individuais.
- `barbershop_date_exceptions`: exceções gerais prevalecem sobre jornada habitual.
- Não permitir profissional associado a duas barbearias na V1.

## 6. Agendamentos
- `appointments`: barbearia, cliente (registro local), profissional, início/fim UTC, timezone de referência, status, origem (CLIENTE/EQUIPE), autor criador, preço total snapshot, duração total snapshot, motivo/status de encerramento, referência ao agendamento original quando reagendamento.
- `appointment_items`: serviços, descrição/nome snapshot, duração snapshot, preço snapshot, ordem.
- `appointment_events`: trilha append-only de eventos: solicitação, confirmação, recusa, cancelamento, indisponibilidade, reagendamento, substituição, não comparecimento, não atendimento do profissional e conclusão.
- `appointment_reschedule_requests`: pedido relacionado ao original, novo horário, estado, solicitante, decisor e decisão.
- `appointment_substitution_proposals`: profissional original, substituto proposto, estado de aceite do cliente, timestamps e autores.
- `appointment_cancellation_reasons`: catálogo de motivos por tipo de ator/operação, ativo/inativo.
- `appointment_nonattendance_records`: tipo de ocorrência CLIENTE_NAO_COMPARECEU ou PROFISSIONAL_NAO_REALIZOU, autor, motivo e instante.
- `appointment_price_history`: valor anterior/novo, motivo e instante para reduções de preço.

### Estados
Estados operacionais sugeridos:
- `AGUARDANDO_CONFIRMACAO`
- `CONFIRMADO`
- `RECUSADO`
- `CANCELADO`
- `INDISPONIVEL`
- `CONCLUIDO`
- `NAO_COMPARECEU`
- `NAO_REALIZADO_PELO_PROFISSIONAL`
- `SUBSTITUIDO`

Não misturar `NAO_COMPARECEU` com `NAO_REALIZADO_PELO_PROFISSIONAL`. Os eventos devem identificar também o tipo de ocorrência, ator e motivo.

### Integridade concorrente
A confirmação de um agendamento deve ser transacional. Implementar estratégia robusta para impedir intervalos sobrepostos para o mesmo profissional, incluindo confirmações simultâneas. Avaliar constraint de exclusão PostgreSQL (`btree_gist` + `tstzrange`) para reservas ativas, ou bloqueio transacional por profissional/dia seguido de consulta e atualização. A solução escolhida deve ser testada com transações paralelas. Solicitações pendentes não entram na restrição de reserva.

## 7. Disponibilidade e lista de espera
- `availability_interests`: cliente, barbearia, profissional, serviços, data inicial/final, faixa de horário, ativo.
- `availability_interest_services`: serviços de cada interesse.
- `availability_transitions`: trilha de mudança indisponível→disponível que permite notificar novamente em novas liberações.
- A disponibilidade é calculada, não armazenada como verdade permanente.
- Não notificar interesse fora da janela máxima de 30 dias; iniciar verificação quando entrar na janela.

## 8. Notificações e comunicação
- `notifications`: evento, conteúdo, link interno/referência, criado em.
- `notification_recipients`: destinatário, lido em, canal preferido.
- `notification_deliveries`: canal, estado, tentativas, próxima tentativa, erro sanitizado.
- `notification_preferences`: interna/WhatsApp/e-mail.
- `barbershop_announcements`: comunicado, período, fixado, autor, histórico.
- `barbershop_photos`, `professional_photos` ou estrutura genérica de mídia com tenant e autorização.

## 9. Avaliações e moderação
- `reviews`: cliente, agendamento concluído, barbearia, profissional, nota 1–5, comentário, visibilidade, removido em.
- `review_reports`: denunciante, motivo, estado e análise.
- `moderation_actions`: administrador, justificativa, ação, conteúdo afetado.
- Preservar texto original em trilha interna protegida quando removido publicamente, respeitando política de retenção.

## 10. Suporte e LGPD
- `support_tickets`, `support_messages`, `support_attachments`, `support_categories`, `support_status_history`.
- `privacy_requests`: tipo (cópia, correção, exclusão, revisão), estado, solicitante e prazos.
- `data_export_jobs`: exportação de dados, estado, expiração do arquivo e auditoria.
- Arquivos em armazenamento privado, nunca em diretório público; URLs temporárias e autorização por chamado.

## 11. Auditoria e administração
- `audit_events`: ator real, perfil/contexto, barbearia, ação, entidade, ID, instante, IP quando legalmente apropriado, user-agent, correlation ID e payload anterior/novo minimizado.
- Auditoria append-only, sem edição/exclusão pela aplicação.
- `global_settings`, `maintenance_windows`, `admin_notifications`.
- `invitations`: destinatário, papel, barbearia, token hash, expiração, estado e uso.

## 12. Índices e constraints essenciais
- Índices em `barbershop_id`, `professional_id`, `customer_id`, status, início/fim e timestamps de consulta.
- Índice único para e-mail normalizado não nulo.
- Índice único para telefone verificado quando aplicável e compatível com regras de compartilhamento.
- Constraint de nota entre 1 e 5.
- Constraint de preço não negativo e duração positiva.
- Constraint de um barbeiro com apenas um vínculo ativo na V1.
- Constraint de um único comunicado fixado por barbearia.
- FK e checagem de tenant para evitar referências cruzadas entre barbearias.
- Índice/constraint de exclusão para impedir reservas confirmadas sobrepostas do mesmo profissional.

## 13. Migrations
Flyway:
- `V1__create_identity_and_auth.sql`
- `V2__strengthen_mfa_challenges.sql` (migration já existente de endurecimento da autenticação)
- `V3__create_barbershops_and_memberships.sql`
- `V4__create_customers.sql`
- `V5__create_services_and_professionals.sql`
- `V6__create_working_hours_and_absences.sql`
- `V7__create_appointments_and_items.sql`
- `V8__create_appointment_events_and_rescheduling.sql`
- `V9__create_notifications.sql`
- `V10__create_reviews_and_moderation.sql`
- `V11__create_support_and_privacy.sql`
- `V12__create_audit_and_global_settings.sql`
- Outras migrations incrementais conforme evolução.

Nunca editar migration já aplicada em ambiente compartilhado; criar nova migration corretiva.
