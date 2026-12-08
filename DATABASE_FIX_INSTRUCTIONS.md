# CityFix database setup

CityFix uses PostgreSQL. Create a dedicated, empty database for each environment
and supply the connection and JWT settings through environment variables. See
the [PostgreSQL migration report](CITYFIX_POSTGRESQL_MIGRATION.md) for Windows
setup and the automated integration suite.

Spring Boot runs the versioned Flyway migrations in
[`src/main/resources/db/migration`](src/main/resources/db/migration) on startup.
Hibernate validates the resulting schema. Keep the legacy MySQL database as a
separate data source if its records will be imported in a future phase.
