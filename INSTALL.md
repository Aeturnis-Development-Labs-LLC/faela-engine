# Installing Faela

Two ways to run it: the **Docker Compose** dev stack (recommended — one command),
or a **manual** setup against your own MariaDB and Payara Micro.

## Prerequisites

- **JDK 25** (e.g. [Temurin](https://adoptium.net/))
- **Maven 3.9+**
- **Docker** (for the Compose path) — or **MariaDB 11.x** + **Payara Micro 7** (manual)

## Option A — Docker Compose (recommended)

```bash
# build the three deployed wars (Angular apps are not needed to log in)
mvn -pl karchan,karchangame -am package -DskipTests

# MariaDB + Flyway (schema + dev seed) + Payara Micro
docker compose up --build
```

The stack (`compose.yaml`) has three services:

| Service | Image | Role |
| --- | --- | --- |
| `db` | `mariadb:11.4` | database `mmud`, port 3306 |
| `flyway` | `flyway/flyway:11` | applies `db/migration` (schema) + `db/dev` (dev seed), then exits |
| `app` | built from `docker/payara/Dockerfile` | Payara Micro 7 (JDK 25) serving the wars on port 8080 |

Log in as a seeded player (password `secret` for all seeded accounts):

```bash
curl -i -u Hotblack:secret http://localhost:8080/
```

`docker compose down` stops the stack (keeps the data volume); `docker compose down -v` also
discards the database.

> **Dev-only.** The Compose stack ships throwaway credentials, a throwaway JWT key, and the
> `db/dev` seed. Never point it at real data.

## Option B — Manual (your own MariaDB + Payara Micro)

1. **Database.** Create a database and apply the schema + (optionally) the dev seed with Flyway:
   ```bash
   # schema only
   flyway -url=jdbc:mariadb://localhost:3306/mmud -user=... -password=... \
     -locations=filesystem:db/migration migrate
   # add the dev seed too
   flyway ... -locations=filesystem:db/migration,filesystem:db/dev migrate
   ```
   The baseline lives in `db/migration/V1__baseline.sql`; it is generated from the JPA entities
   (see `tools/schemagen/`). Production deployments apply only `db/migration`.

2. **Datasource.** Payara Micro needs a `jdbc/mmud` resource. The committed
   `docker/payara/postboot.asadmin` shows the exact `create-jdbc-connection-pool` /
   `create-jdbc-resource` commands; pass it with `--postbootcommandfile` and add the MariaDB
   driver with `--addlibs`.

3. **Configuration.** Provide the MicroProfile Config keys documented in
   [`config/microprofile-config.properties.example`](config/microprofile-config.properties.example)
   — as environment variables (e.g. `KARCHAN_JWT_SECRET_KEY`) or a `microprofile-config.properties`
   on the classpath. Required keys are validated at boot and fail deployment with a clear message
   if missing.

4. **Deploy** the `faela-web` and `faela-game` wars with `--deploy`. Context roots come from each war's
   `payara-web.xml` (`/`, `/faela-game`). Player images at `/images/player/*` are served by `faela-web`.

The upstream `karchangame/INSTALL` file has additional historical notes.
