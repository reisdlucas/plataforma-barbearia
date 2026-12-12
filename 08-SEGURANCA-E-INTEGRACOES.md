# 08 — Segurança, Privacidade e Integrações

## 1. Autenticação
- Login por e-mail e senha.
- Recuperação por e-mail.
- Convite para gerente/barbeiro.
- MFA obrigatório para administrador global e gerente; opcional para barbeiro e cliente.
- TOTP por aplicativo autenticador ou código por e-mail.
- Dez códigos de recuperação, uso único; armazenar hash; regenerar invalida anteriores.
- Três tentativas incorretas consecutivas bloqueiam por 30 minutos.
- Login bem-sucedido zera contador.
- Alertas por e-mail em bloqueio e novo dispositivo/navegador.
- Política de senha configurável globalmente: padrão mínimo 8 caracteres, maiúscula, minúscula, número e caractere especial; não igual a e-mail/nome de usuário; não reutilizar últimas cinco; troca a cada 90 dias, configurável.
- Senhas armazenadas com algoritmo moderno de hash adaptativo (Argon2id preferencialmente; alternativa bcrypt com parâmetros atuais).
- Segredos e tokens nunca em texto puro nos logs ou banco.

## 2. Sessões e autorização
- Todos os endpoints devem validar identidade, perfil, vínculo e escopo de barbearia.
- Gerente só acessa a barbearia vinculada.
- Barbeiro só acessa agenda própria e dados permitidos.
- Cliente só acessa seus dados e agendamentos.
- Administrador global tem acesso global com auditoria do ator.
- Inativação de conta revoga sessões.
- Usuário pode encerrar sessões individualmente ou todas as outras.
- Não encerrar sessão automaticamente por inatividade na V1.
- Proteção CSRF se autenticação por cookie; CORS restrito aos domínios configurados.
- Rate limiting em autenticação, recuperação, envio de códigos e endpoints públicos suscetíveis a abuso.

## 3. Recuperação e alteração de contatos
- E-mail novo só substitui o antigo após confirmação de código no novo endereço.
- Telefone novo só substitui o antigo após código via SMS ou WhatsApp.
- O usuário escolhe SMS ou WhatsApp como método de validação.
- Pelo menos um meio de recuperação confirmado entre SMS e WhatsApp.
- Mudanças notificam contato anterior e geram auditoria.
- Redefinição administrativa de MFA exige verificação de identidade, auditoria, notificação e encerramento das sessões; usuário deverá configurar MFA novamente.

## 4. LGPD
- Registrar versão, usuário, data e hora do aceite de Termos/Política.
- Nova versão exige novo aceite.
- Disponibilizar solicitação de cópia de dados.
- Workflow para correção de dados não editáveis pelo usuário.
- Solicitação de exclusão de dados específicos, respeitando retenção legal/operacional.
- Exclusão de conta: confirmação, prazo de 7 dias para cancelamento, status pendente; depois anonimização de dados pessoais necessários e bloqueio de acesso.
- Solicitação de revisão de decisões automatizadas com análise administrativa e justificativa.
- Minimização de dados, controle de acesso, criptografia em trânsito e em repouso quando suportada.
- Definir prazos de retenção e base legal em política operacional; não presumir eliminação de registros necessários.

## 5. Auditoria
Registrar:
- ator real e perfil;
- barbearia/tenant afetado;
- ação e entidade;
- identificador do registro;
- instante UTC;
- valores anteriores/novos quando apropriado;
- motivo obrigatório quando regra exigir;
- correlation ID e contexto técnico minimizado.
Auditoria é append-only para a aplicação e não pode ser editada/excluída por usuários comuns.

## 6. Integrações externas
### E-mail
Usos: convites, recuperação, códigos MFA, alertas de segurança, notificações, LGPD e suporte. Implementar adaptador/provedor configurável, templates e fila/outbox. Não acoplar regra de negócio a um único fornecedor.

### WhatsApp
Usos: notificações opcionais, validação de telefone e confirmação de agendamentos criados pela equipe. Usar provedor/API oficial e templates aprovados quando exigidos. Não enviar mensagens sem consentimento/preferência aplicável. Não expor telefone pessoal de barbeiro.

### SMS
Usos: validação de telefone quando usuário escolher SMS. Provedor configurável.

### Mapas/geolocalização
Usar geolocalização do navegador apenas com permissão. Se negada, permitir cidade/bairro manual. Abstrair provedor de mapas/geocodificação; não bloquear busca manual quando integração falhar.

### Armazenamento de arquivos
Fotos, anexos de suporte e exportações devem ficar em armazenamento privado, com autorização, validação MIME/extensão, limite de tamanho, nomes aleatórios, antivírus quando disponível e URLs temporárias.

## 7. Notificações externas
- Notificação interna é obrigatória e fonte permanente.
- E-mail e WhatsApp são canais opcionais por preferência.
- Até três tentativas com intervalos progressivos.
- Erros externos não podem desfazer uma transação de agendamento já confirmada.
- Usar transactional outbox e worker assíncrono.
- Sanitizar logs para não armazenar conteúdo sensível desnecessário.

## 8. Manutenção
- Administrador global pode agendar/ativar/desativar.
- Mensagem pública de manutenção.
- Páginas públicas de consulta continuam acessíveis; login/cadastro/agendamento ficam bloqueados para usuários comuns.
- Administrador global mantém acesso.
- Registrar auditoria e avisos prévios conforme preferências.
