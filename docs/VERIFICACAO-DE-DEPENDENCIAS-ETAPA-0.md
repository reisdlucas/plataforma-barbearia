# Verificação de stack e dependências — Etapa 0

Data: 12/12/2026. O relatório Maven completo desta etapa está em [`dependency-tree-etapa-0.txt`](dependency-tree-etapa-0.txt). Regenere-o a partir de `backend/` com:

```powershell
./mvnw.cmd -B dependency:tree "-DoutputFile=target/dependency-tree.txt"
```

## Compatibilidade conferida

- Spring Boot `4.2.0` declara compatibilidade com Java até 27.
- Angular `22.x` aceita Node `22.22.3+`, `24.15.0+` e `26.x`, TypeScript `6.0.x` e RxJS `6.5.3` ou `7.4.0+`. O projeto mantém Node 24.24.0 como runtime fixado.
- O pacote Angular CLI `22.3.3` não existe no registry consultado; CLI `22.3.1` foi usado com Angular Core `22.3.3` (os pacotes têm cadências de patch diferentes).
- Flyway `13.13.0` está publicado e a documentação do produto lista PostgreSQL 18 como suportado pelo módulo `flyway-database-postgresql`.
- A imagem oficial `postgres:18.7` existe. PostgreSQL 18 mudou o volume persistente oficial para `/var/lib/postgresql`, configuração usada no Compose.

## Dependências resolvidas pelo Maven BOM

- Spring Framework `7.1.0`
- Spring Security `7.2.0`
- Hibernate ORM `7.4.15.Final`
- PostgreSQL JDBC `42.7.14`
- H2 de teste `2.5.252`
- JUnit Jupiter `6.1.3`
- Maven Wrapper `3.3.4`, distribuindo Maven `3.9.16`

## Resultados e limites desta verificação

- O `clean verify` do backend passou com Temurin `27.0.1.1`, usando a configuração de release Java 27 do projeto: 1 teste passou e Checkstyle encontrou zero violações.
- Frontend validado com Node `24.24.0`: build passou, 2 testes passaram, lint e Prettier passaram. `npm ci --offline` também concluiu a instalação a partir do lockfile e encontrou zero vulnerabilidades.
- A instalação local existente era JDK 21 e Node 26. Para alinhar os testes à stack exata, os binários JDK 27 e Node 24 foram usados de forma portátil em diretório temporário; nenhum deles foi instalado globalmente ou incluído no repositório.
- O Docker Compose passou na validação sintática, mas o Docker daemon não estava ativo; não foi possível construir imagens nem subir os serviços nesta máquina.

## Fontes oficiais consultadas

- [Spring Boot — System Requirements](https://docs.spring.io/spring-boot/system-requirements.html)
- [Angular — Version compatibility](https://angular.dev/reference/versions)
- [Flyway — Release notes](https://documentation.red-gate.com/fd/release-notes-for-flyway-engine-179732572)
- [Flyway — PostgreSQL database support](https://documentation.red-gate.com/flyway/reference/database-driver-reference/postgresql-database)
- [PostgreSQL — Official Docker image](https://hub.docker.com/_/postgres)
