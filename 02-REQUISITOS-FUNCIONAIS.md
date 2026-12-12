# 02 — Requisitos Funcionais

Este documento descreve o que o sistema deve oferecer. As regras detalhadas e invariantes estão em `03-REGRAS-DE-NEGOCIO.md`.

## RF-01 — Autenticação e contas
- Uma tela de login para todos os perfis, com e-mail e senha.
- Redirecionar o usuário para a área correspondente ao perfil.
- Cadastro livre de cliente.
- Gerentes e barbeiros criados por convite ou administração.
- Recuperação de senha por e-mail.
- Primeiro acesso do gerente por convite e definição de senha.
- Bloqueio temporário após três tentativas consecutivas incorretas por 30 minutos; login bem-sucedido zera o contador.
- Contagem regressiva durante bloqueio e e-mail de alerta.
- E-mail de alerta para login bem-sucedido em novo dispositivo/navegador.
- 2FA obrigatório para administrador global e gerente; opcional para barbeiro e cliente.
- Métodos de 2FA: código por e-mail ou aplicativo autenticador TOTP.
- Dez códigos de recuperação de uso único; regeneração invalida os anteriores.
- Usuário consulta sessões, identifica dispositivos e encerra sessões individualmente ou todas as demais.
- Sem encerramento automático de sessão por inatividade na V1.

## RF-02 — Administração global
- Dashboard global com indicadores de barbearias, usuários, clientes e agendamentos.
- Cadastrar barbearias e criar novo gerente para cada cadastro.
- Cadastrar outros administradores globais.
- Gerenciar/inativar/reativar contas de gerentes e barbeiros individualmente.
- Substituir gerente responsável por uma barbearia por fluxo de convite.
- Consultar e administrar clientes da plataforma.
- Consultar avaliações, denúncias e histórico.
- Suspender barbearia ou inativar barbeiro preventivamente.
- Configurar política de senha, validade de convites, notificações padrão e parâmetros globais.
- Consultar auditoria imutável com filtros.
- Ativar/desativar manutenção, agendar início/fim e configurar mensagem.
- Manter páginas públicas acessíveis durante manutenção; bloquear áreas internas, login, cadastro e agendamento para usuários comuns; administradores globais continuam acessando.

## RF-03 — Cadastro e gestão de barbearias
- Cadastro somente por administrador global.
- Campos: nome obrigatório; CNPJ opcional; telefone obrigatório; e-mail opcional.
- Endereço: CEP, logradouro, número, bairro, cidade e UF obrigatórios; complemento opcional.
- Dados do gerente: nome, CPF, telefone e e-mail de acesso obrigatórios.
- Status inicial pendente até aceite do convite e definição de senha pelo gerente; então barbearia ativa.
- Gerente pode editar os dados da própria barbearia, mas não cadastrar outra.
- Perfil público com galeria, telefone/WhatsApp oficial, redes sociais oficiais e avaliações.

## RF-04 — Gerência da barbearia
- Cadastrar, editar e inativar barbeiros.
- Cadastrar, editar e inativar serviços.
- Gerenciar serviços habilitados por barbeiro.
- Gerenciar jornada, intervalos, folgas, exceções e bloqueios.
- Visualizar agenda geral e solicitações de todos os barbeiros.
- Confirmar/recusar solicitações em nome do barbeiro.
- Cancelar e reagendar reservas conforme regras.
- Registrar não atendimento causado pelo profissional.
- Concluir atendimento em nome do barbeiro.
- Consultar relatórios e avaliações da barbearia.
- Publicar comunicados públicos com período de validade; um comunicado fixado por vez.

## RF-05 — Barbeiro
- Consultar agenda própria em visões diária, semanal e mensal.
- Calendário mostra somente agendamentos confirmados; solicitações pendentes ficam em área separada com contador.
- Receber modal individual para cada nova solicitação; fechar modal não trata a solicitação.
- Confirmar ou recusar solicitações próprias.
- Abrir detalhes do agendamento e executar ações permitidas conforme status.
- Cancelar reservas confirmadas.
- Registrar diretamente não comparecimento do cliente.
- Concluir atendimento.
- Cadastrar bloqueios/ausências próprias.
- Consultar relatórios próprios e avaliações recebidas.
- Receber aviso quando gerente agir em seu nome.

## RF-06 — Cliente
- Criar conta e editar nome, telefone principal e e-mail.
- Alterar senha informando senha atual e nova.
- Escolher barbearia, serviços, barbeiro, data e horário.
- Enviar solicitação e acompanhar estado.
- Cancelar solicitação pendente.
- Cancelar agendamento confirmado a qualquer momento, inclusive próximo do horário, sem taxa.
- Solicitar reagendamento ilimitado, respeitando disponibilidade e janela de agendamento.
- Cancelar pedido de reagendamento antes da aprovação.
- Consultar histórico: futuros, pendentes, realizados, cancelados e não realizados.
- Receber notificações internas obrigatórias e canais externos conforme preferência.
- Favoritar barbearias e barbeiros.
- Avaliar atendimento concluído: nota de 1 a 5 e comentário opcional.
- Denunciar avaliações ou comportamento inadequado.
- Solicitar cópia, correção ou exclusão de dados, conforme LGPD.
- Solicitar exclusão da conta com prazo de 7 dias para cancelamento; após prazo, anonimizar dados pessoais necessários e bloquear acesso.

## RF-07 — Serviços
- Serviço contém nome, descrição opcional, duração em minutos, preço em BRL e status ativo/inativo.
- Gerente administra serviços da barbearia.
- Cada barbeiro possui lista de serviços habilitados.
- Cliente só vê barbeiros habilitados para todos os serviços selecionados.
- Serviços inativos não aparecem em novos agendamentos.
- Alterações não reescrevem dados históricos; regras de preço especiais estão em `03-REGRAS-DE-NEGOCIO.md`.

## RF-08 — Agenda e disponibilidade
- Gerente define horário de funcionamento da barbearia.
- Gerente administra jornada individual de cada barbeiro.
- Jornada suporta dias, início/fim, intervalos e folgas.
- Exceções por data valem para todos os barbeiros e prevalecem sobre a jornada habitual.
- Barbeiro pode cadastrar bloqueios próprios; gerente pode cadastrar para qualquer barbeiro.
- Disponibilidade considera jornada, intervalos, exceções, bloqueios, reservas confirmadas, duração total e serviços habilitados.
- Antecedência máxima comum de 30 dias; sem antecedência mínima.
- Solicitações pendentes não bloqueiam horário.

## RF-09 — Agendamentos
- Um agendamento pode conter vários serviços realizados pelo mesmo barbeiro.
- O sistema soma duração e valor dos serviços.
- Fluxo do cliente: escolher barbearia → serviços → barbeiro → data/horário → revisar → autenticar, se necessário → enviar solicitação.
- A solicitação nasce pendente e só fica reservada após confirmação.
- Confirmação deve ser atômica e impedir conflitos simultâneos.
- Solicitações concorrentes perdedoras tornam-se indisponíveis e geram notificação.
- Cliente, barbeiro e gerente podem cancelar reserva confirmada.
- Reagendamento mantém original confirmado até aprovação do novo pedido.
- A equipe pode criar agendamento em nome de cliente; nasce confirmado se disponibilidade real for validada.
- Cadastro simplificado da equipe usa nome e telefone, é exclusivo da barbearia e não cria acesso à plataforma.

## RF-10 — Substituição de profissional
- Permitir propor profissional substituto habilitado para todos os serviços e disponível.
- O cliente deve aceitar explicitamente a substituição antes de ela ser efetivada.
- Se o cliente não aceitar, o agendamento original não é alterado; a equipe deverá tratar a situação conforme fluxo de reagendamento/cancelamento sem taxa.
- Preservar profissional original, substituto, autor, data e decisão do cliente.

## RF-11 — Não comparecimento e não atendimento
- Barbeiro pode registrar diretamente o não comparecimento do cliente.
- Gerente também pode registrar o não comparecimento do cliente.
- Não exigir confirmação adicional do gerente para o registro feito pelo barbeiro.
- Somente gerente pode registrar que o profissional não conseguiu realizar o atendimento por atraso/ausência.
- Registro de não atendimento do profissional fica disponível quando faltarem 10 minutos para o fim do horário reservado.
- Motivo obrigatório; cliente notificado e pode solicitar novo horário.
- Não marcar automaticamente não comparecimento apenas pelo relógio.
- Ocorrências devem ser diferenciadas no histórico e nos relatórios.

## RF-12 — Conclusão do atendimento
- Barbeiro ou gerente pode concluir atendimento.
- Gerente pode concluir em nome do barbeiro.
- Registrar autor real da ação, profissional responsável, data/hora e serviços realizados.
- Notificar barbeiro quando gerente concluir em seu nome.
- Somente atendimentos efetivamente realizados entram na produtividade e nos valores gerados.

## RF-13 — Notificações
- Central interna obrigatória para todos os perfis.
- WhatsApp e e-mail opcionais por preferência.
- Preferências: interna; interna + WhatsApp; interna + e-mail; interna + ambos.
- Histórico permanente, sem exclusão manual/automática.
- Marcar como lida ao acessar; contador numérico de não lidas.
- Clique direciona ao registro relacionado.
- Até três tentativas automáticas progressivas para falha de canal externo; registrar falhas.
- Eventos incluem solicitação, decisão, cancelamento, reagendamento, indisponibilidade, substituição, conclusão, comunicados, suporte e segurança.

## RF-14 — Produtividade e relatórios
- Barbeiro consulta quantidade de serviços realizados por dia/semana/mês, quais serviços e valor total gerado.
- Gerente consulta produtividade por barbeiro, comparação entre profissionais, quantidades e valores por período.
- Exibir confirmados não realizados e motivos.
- Indicador de comparecimento pode ser calculado com denominador claramente definido.
- Filtros por período, profissional e status/tipo.
- Exibição na plataforma e exportação PDF; administração também pode exportar CSV.
- Cancelamentos podem ser contados estatisticamente, nunca gerar receita, multa ou taxa.

## RF-15 — Busca e descoberta
- Buscar por nome, cidade/bairro, proximidade, barbeiro, serviço e avaliação.
- Filtros combináveis: data/disponibilidade e faixa de preço.
- Geolocalização do navegador opcional; se negada, cidade/bairro manual.
- Ordenação: proximidade (padrão quando localização disponível), melhor avaliação, nome e menor preço.
- Lista e mapa com filtros sincronizados.
- Páginas públicas de barbearia e barbeiro sem login.
- Perfil público do barbeiro: foto, nome, especialidades, serviços, nota, vínculo e biografia.
- Fotos/galerias administradas por gerente e barbeiro conforme permissões; sem aprovação prévia, sujeitas à moderação por denúncia.
- Visitante pode iniciar fluxo; autenticação exigida para concluir solicitação.
- Favoritos e links compartilháveis.

## RF-16 — Lista de espera / interesse
- Cliente pode criar vários interesses simultâneos para barbearias/barbeiros diferentes.
- Cada interesse vincula barbearia, serviços, barbeiro, intervalo de datas e faixa de horários.
- Área separada dos agendamentos.
- Cliente remove manualmente; sem remoção automática ao passar a data.
- Notificar todos os interessados quando horários dentro da faixa se tornarem disponíveis.
- Notificação não reserva o horário.
- Cada nova transição de indisponível para disponível pode gerar nova notificação.
- Faixa pode ultrapassar 30 dias; monitoramento só começa quando a data entrar na janela de agendamento permitida.

## RF-17 — Suporte e LGPD
- Central de suporte para todos; chamados encaminhados somente ao administrador global.
- Usuário abre chamado com assunto, descrição e anexos; acompanha status, respostas e histórico.
- Prioridade classificada pelo administrador: baixa, média, alta ou urgente.
- Fluxo: aberto → análise/resolução → aguardando reteste do usuário → usuário fecha ou responde para reabrir análise.
- Aguardando reteste não expira automaticamente.
- Chamado encerrado não reabre; novo chamado pode referenciar o anterior.
- Até 10 MB por arquivo e 5 arquivos por mensagem; validar tipos permitidos.
- Cada usuário vê apenas seus chamados; administrador vê todos; gerente não vê chamados de barbeiros/clientes.
- Aceite de Termos e Política no cadastro, com versão/data/hora/usuário.
- Nova versão exige novo aceite no próximo acesso.
- Solicitação de cópia, correção e exclusão de dados.
- Canal de revisão de decisões automatizadas.

## RF-18 — Preferências e perfil
- Gerente e barbeiro editam nome, telefone e e-mail.
- Alteração de e-mail exige código enviado ao novo endereço; o antigo permanece até confirmação.
- Alteração de telefone exige código via SMS ou WhatsApp; o antigo permanece até confirmação.
- Pelo menos um meio de recuperação entre SMS e WhatsApp deve estar confirmado; o usuário escolhe o método.
- Mudanças de contato/senha notificam o contato anterior e geram auditoria.
- Sem foto de perfil de usuário na V1; fotos públicas de barbearias e barbeiros são permitidas.
- Tema claro/escuro/automático.
- Idiomas PT-BR padrão, inglês e espanhol; arquitetura preparada para novos idiomas.
- Preferências de notificações e suporte.

## RF-19 — Manutenção da plataforma
- Administrador global pode ativar/desativar manutenção, agendar período e definir mensagem.
- Durante manutenção, áreas públicas de consulta permanecem acessíveis; login, cadastro e agendamento ficam indisponíveis para usuários comuns.
- Administradores globais continuam acessando.
- Registrar alterações na auditoria e permitir aviso antecipado por canais configurados.

## RF-20 — Comunicados da barbearia
- Gerente cria, edita e remove comunicados públicos.
- Comunicado tem início e validade; vencido deixa de estar ativo, mas permanece no histórico.
- Um comunicado fixado por vez por barbearia.
- Clientes que favoritaram recebem notificação interna; canais externos seguem preferências.
- Não existe envio manual de mensagens individuais do gerente para clientes.
