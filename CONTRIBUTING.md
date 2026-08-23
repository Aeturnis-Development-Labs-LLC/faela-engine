# Contributing to Faela

Faela is a hardening fork of [Land of Karchan](https://github.com/maartenl/Land-of-Karchan). The
goal is a solid, dependable base: green builds, real tests, and small reviewable changes. Thanks for
helping.

## Getting set up

See [INSTALL.md](INSTALL.md). In short: JDK 25, Maven 3.9+, Docker; then
`mvn -pl karchan,karchangame -am package -DskipTests` and `docker compose up --build`.

## Building & testing

```bash
mvn verify          # full reactor: Java modules + both Angular wars
mvn -pl karchanentities,karchan,karchangame -am verify   # backend + tests only
```

The Angular apps build through the Maven reactor (`frontend-maven-plugin` downloads a pinned Node —
no global `ng` needed). CI runs the backend tests, both Angular builds, and a Docker Compose smoke
test that boots the stack and logs in; all must be green.

## Making changes

- **Branch** off `main`; keep pull requests focused and small.
- **Match the surrounding code** — its formatting, naming, and idioms.
- **Scope discipline.** This is a hardening effort tracked by milestones in
  [`docs/`](docs/README.md). Some renames are deliberately deferred (Java packages, WAR context
  roots, source directory names); please don't fold them into unrelated changes.
- **Commits** use [Conventional Commits](https://www.conventionalcommits.org/)
  (`build:`, `fix:`, `ci:`, `docs:`, …) as the existing history does.
- **Versioning** is CalVer via a single `${revision}` property in the root `pom.xml`; see
  [CHANGELOG.md](CHANGELOG.md#versioning). Record user-visible changes under `[Unreleased]`.
- **Database changes** are Flyway migrations. Add a new `db/migration/V<n>__*.sql`; never edit an
  already-released migration. Dev-only data goes in `db/dev`.

## Reporting bugs

Open a GitHub issue with steps to reproduce. If it needs a running instance, the Compose stack
(above) is the quickest way to reproduce and attach logs (`docker compose logs`).

## Security

Please report vulnerabilities privately — see [SECURITY.md](SECURITY.md). Do not open a public
issue for a security problem.

## License

By contributing you agree that your contributions are licensed under the project's **GPL-3.0**
license.
