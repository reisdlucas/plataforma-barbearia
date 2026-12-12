# ADR-001 — Sessões web e proteção CSRF

- **Status:** aceita para a V1
- **Data:** 12/12/2026

## Contexto

A aplicação é web first-party e precisa permitir que cada usuário consulte e encerre sessões por dispositivo. A especificação exige proteção CSRF quando se usa cookie, proíbe encerramento automático por inatividade e proíbe guardar tokens em texto puro.

## Decisão

- Usar sessão HTTP no servidor com cookie `BARBER_SESSION`, `HttpOnly`, `SameSite=Lax` e `Secure` nos ambientes HTTPS.
- Manter proteção CSRF ativa e transportar o token CSRF em memória no frontend; a API expõe o token por endpoint dedicado.
- Configurar a sessão para não expirar por inatividade, como exige RF-01.
- Persistir em `user_sessions` somente o SHA-256 do ID da sessão, junto de metadados mínimos do dispositivo e revogação. Um filtro valida a sessão registrada nas requisições autenticadas.
- Logout revoga somente a sessão corrente; o encerramento individual e de outras sessões usa operações próprias. O identificador bruto do cookie não é gravado em banco nem em logs.
- CORS é configurado por origens exatas em `CORS_ALLOWED_ORIGINS`, com credenciais e cabeçalhos CSRF; não aceita wildcard.
- MFA obrigatório para `ADMIN_GLOBAL` e `GERENTE` oferece TOTP ou e-mail verificado. Clientes e barbeiros podem configurar MFA opcionalmente em sessão autenticada. Os endpoints de configuração por desafio recusam substituir um fator já ativo.
- O bootstrap do primeiro administrador é opcional e depende das variáveis `BOOTSTRAP_ADMIN_*`, `BOOTSTRAP_TERMS_VERSION` e `BOOTSTRAP_PRIVACY_VERSION`; não existem credenciais padrão e o aceite de documentos fica registrado.

## Consequências

- A V1 é um monólito de instância única; reiniciar o processo encerra as sessões mantidas em memória e requer novo login. Essa consequência é operacional, não altera regras de produto; se a operação futura exigir continuidade entre instâncias/reinícios, será necessário adotar armazenamento de sessão que proteja o segredo do identificador.
- Frontend e API devem usar proxy same-origin em desenvolvimento ou CORS explícito com credenciais em produção; CSRF não será desativado para contornar origem cruzada.
- MFA obrigatório para administrador global e gerente e a autorização por papel continuam verificadas no backend.
