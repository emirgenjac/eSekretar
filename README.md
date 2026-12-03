# eSekretar

Desktop evidencija studenata — JU Studentski centar Zenica.

[![CI](https://github.com/emirgenjac/eSekretar/actions/workflows/ci.yml/badge.svg)](https://github.com/emirgenjac/eSekretar/actions/workflows/ci.yml)

## Pokretanje (razvoj)

Treba JDK 25 i Docker Desktop.

```text
mvn javafx:run
```

Ulazna klasa u IDE-u: `ba.sczenica.esekretar.Launcher`.

Aplikacija podiže MySQL 8 na portu 3307. Baza, korisnik i lozinka su `esekretar`. To nije lični MySQL nalog. Detalji su u `eSekretar/TIM-DOKUMENTACIJA.md`, sekcija 6.2.

## CI

Pull request na `main` pokreće `.github/workflows/ci.yml` (Temurin 25, unit testovi i Flyway smoke na MySQL 8).

Tag `v*` (npr. `v0.1.0`) pokreće `.github/workflows/release.yml` i na Release stavlja Windows zip (`jpackage`) i zip JAR-a sa bibliotekama.
