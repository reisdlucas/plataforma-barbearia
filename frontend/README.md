# Frontend da Plataforma de Barbearias

Aplicação Angular 22 standalone. As áreas públicas e autenticadas serão carregadas por feature e com lazy loading conforme o plano de implementação.

## Execução local

Instale Node.js 24.24.0 (ou versão 24.15.0 ou superior da linha 24), depois:

```bash
npm ci
npm start
```

O servidor abre em `http://localhost:4200/`.

## Validações

```bash
npm run build
npm test -- --watch=false
npm run lint
npm run format:check
```

O roteiro de testes usa Vitest. O frontend não é fonte de verdade para permissões, disponibilidade ou concorrência.
