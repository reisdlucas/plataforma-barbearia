# 09 — Plano de Implementação e Testes

## 1. Estratégia
Implementar de forma incremental, mas entregar uma aplicação integrada. Não criar apenas protótipos. Cada etapa deve terminar com build e testes verdes antes de avançar.

## 2. Etapas

### Etapa 0 — Análise e fundação
- Ler todo o pacote.
- Criar repositório e estrutura.
- Criar `AGENTS.md` no repositório.
- Configurar Maven Wrapper, Angular CLI/lockfile, Docker Compose e `.env.example`.
- Configurar lint, formatadores, testes e pipeline CI.
- Criar documentação de execução.

### Etapa 1 — Banco e identidade
- PostgreSQL e Flyway.
- Usuários, credenciais, papéis, contatos, sessões, convites e MFA.
- Autenticação, autorização e recuperação.
- Testes de segurança e isolamento.

### Etapa 2 — Barbearias e equipe
- Cadastro global de barbearias e convites de gerente.
- Gestão de membros e permissões.
- Cadastro de barbeiros.
- Dados públicos e configurações da barbearia.

### Etapa 3 — Serviços e agenda
- Serviços e relação profissional-serviço.
- Funcionamento, jornada individual, intervalos, exceções e bloqueios.
- Cálculo de disponibilidade e fuso horário.
- Testes de fronteira de horários e duração.

### Etapa 4 — Agendamento
- Fluxo público do cliente.
- Solicitações pendentes.
- Confirmação/recusa.
- Concorrência transacional e encerramento de solicitações conflitantes.
- Cancelamentos sem taxa.
- Reagendamento e substituição com aceite do cliente.
- Agendamento criado pela equipe.
- Não comparecimento e não atendimento pelo profissional.
- Conclusão.
- Testes concorrentes e ponta a ponta.

### Etapa 5 — Notificações e lista de espera
- Central interna.
- Preferências e entregas externas.
- Outbox, retries e logs.
- Lista de espera e transições de disponibilidade.
- Testes de falha de provedor.

### Etapa 6 — Experiência pública e perfis
- Home, busca, filtros, mapa/lista.
- Perfil de barbearia e barbeiro.
- Favoritos, comunicados e galerias.
- Responsividade e acessibilidade.

### Etapa 7 — Produtividade, avaliações e suporte
- Indicadores e relatórios.
- PDF/CSV conforme perfil.
- Avaliações, denúncias e moderação.
- Suporte e anexos.
- Fluxos LGPD.

### Etapa 8 — Administração global e operação
- Dashboard global.
- Auditoria.
- Configurações globais.
- Manutenção.
- Backup/restauração.
- Hardening de segurança e observabilidade.

### Etapa 9 — Homologação e entrega
- Testes integrados e E2E.
- Testes de carga básicos em endpoints críticos.
- Verificação de acessibilidade.
- Revisão de segurança.
- Documentação de deploy e operação.
- Correção de defeitos.
- Relatório final com limitações conhecidas.

## 3. Critérios gerais de aceite
- Build backend e frontend sem erros.
- Migrations aplicadas em banco limpo.
- Testes automatizados passando.
- Nenhum acesso cruzado entre tenants.
- Permissões validadas no backend.
- Concorrência de confirmação testada com operações paralelas.
- Nenhum cancelamento gera taxa/multa/cobrança.
- Histórico/auditoria preservados.
- Fluxos principais funcionam de ponta a ponta.
- Docker Compose sobe aplicação e dependências.
- README permite configurar e executar do zero.

## 4. Cenários de teste obrigatórios em BDD/Gherkin

### Concorrência
```gherkin
Funcionalidade: Confirmação concorrente de agendamentos
  Cenário: Duas solicitações conflitantes são confirmadas simultaneamente
    Dado que existem duas solicitações pendentes para o mesmo profissional e intervalo
    Quando dois operadores tentam confirmar as solicitações ao mesmo tempo
    Então apenas uma confirmação deve ser efetivada
    E a outra solicitação deve ser encerrada como indisponível
    E os clientes devem receber as notificações correspondentes
```

### Cancelamento sem taxa
```gherkin
Funcionalidade: Cancelamento sem cobrança
  Esquema do Cenário: Cancelamento por qualquer perfil
    Dado que existe um agendamento confirmado
    Quando <ator> cancela o agendamento com um motivo válido
    Então o agendamento deve ser cancelado
    E o autor, data, hora e motivo devem ser registrados
    E os envolvidos devem ser notificados
    E nenhuma taxa, multa ou cobrança deve ser gerada

    Exemplos:
      | ator      |
      | cliente   |
      | barbeiro  |
      | gerente   |
```

### Não comparecimento do cliente
```gherkin
Funcionalidade: Registro de não comparecimento do cliente
  Cenário: Barbeiro registra diretamente o não comparecimento
    Dado que existe um agendamento confirmado
    Quando o barbeiro registra que o cliente não compareceu
    Então a ocorrência deve ser registrada sem exigir confirmação posterior do gerente
    E o histórico deve identificar o barbeiro como autor

  Cenário: Gerente registra não comparecimento
    Dado que existe um agendamento confirmado
    Quando o gerente registra que o cliente não compareceu
    Então a ocorrência deve ser registrada
    E o histórico deve identificar o gerente como autor
```

### Não atendimento pelo profissional
```gherkin
Funcionalidade: Registro de não atendimento pelo profissional
  Cenário: Somente gerente registra a ocorrência
    Dado que existe um agendamento confirmado
    E faltam dez minutos para o término do horário reservado
    Quando o gerente registra que o profissional não conseguiu atender
    Então o motivo deve ser obrigatório
    E o cliente deve ser notificado
    E a ocorrência deve ser preservada no histórico
```

### Conclusão
```gherkin
Funcionalidade: Conclusão de atendimento
  Cenário: Gerente conclui em nome do barbeiro
    Dado que existe um agendamento confirmado
    Quando o gerente registra o atendimento como realizado
    Então o sistema deve registrar o gerente como autor
    E manter o barbeiro como profissional responsável
    E registrar data e hora da conclusão
    E notificar o barbeiro
    E incluir o atendimento nos indicadores de produtividade
```

### Substituição
```gherkin
Funcionalidade: Substituição de profissional
  Cenário: Substituição depende do aceite do cliente
    Dado que existe um agendamento confirmado com um profissional
    Quando a equipe propõe outro profissional habilitado
    Então a substituição deve permanecer pendente até a decisão do cliente
    E o profissional original deve permanecer associado enquanto não houver aceite
    Quando o cliente aceita a substituição
    Então o profissional substituto passa a ser o responsável
    E a decisão deve ser registrada no histórico
```

### Isolamento multi-tenant
```gherkin
Funcionalidade: Isolamento de dados entre barbearias
  Cenário: Gerente tenta consultar registro de outra barbearia
    Dado que o gerente está vinculado à barbearia A
    E existe um registro pertencente à barbearia B
    Quando o gerente tenta consultar o registro da barbearia B
    Então o backend deve negar o acesso
    E não deve revelar dados do registro
```

## 5. Relatórios de testes
Cada etapa deve produzir:
- comando executado;
- quantidade de testes;
- aprovados/falhos;
- falhas corrigidas;
- cobertura quando disponível;
- riscos/limitações restantes.
