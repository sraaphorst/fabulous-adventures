# Fabulous Adventures in Data Structures and Algorithms

An independent educational project exploring Eric Lippert's
[*Fabulous Adventures in Data Structures and Algorithms*](https://www.manning.com/books/fabulous-adventures-in-data-structures-and-algorithms),
published by Manning. The book uses C#; we work through its ideas in Kotlin.
This is not an official companion repository.

Sebastian and ℤ are studying the algorithms together, with Codex helping with
review, documentation, tests, and infrastructure. Discovery is the purpose: there
are no deadlines or obligations to finish the book.

## Objectives

- Understand correctness, invariants, complexity, and mathematical connections.
- Compare faithful translations with idiomatic functional Kotlin.
- Explore immutable and persistent structures, folds, and algebraic properties.
- Use Kotest examples and properties, including independent reference comparisons.
- Evaluate useful results for eventual inclusion in Kosmos, our Kotlin mathematics
  library. Kosmos is not a dependency, and migration is a separate decision.

## Current progress

Chapter 1: `org.vorpal.chapter01.LinkedList`, a covariant persistent singly linked
list with `Empty` and `Cons`, constant-time structurally sharing `push`, and a
stack-safe `foldLeft`. Implemented operations include `size`, `filter`, `map`,
`reverse`, `count`, emptiness queries, and string rendering. Strings include a
space after every element; the empty list renders as an empty string.

Traversals use constant stack space. The generated structural equality and hash
functions recurse through tails and can overflow the stack on very deep lists.

## Build and test

Use JDK 25. The Gradle wrapper supplies the project's Gradle version; no system
Gradle installation is needed. Dependency resolution requires network access on
the first run. The configured toolchain resolver can provision JDK 25 if needed.

```sh
./gradlew build
./gradlew test --rerun-tasks
```

On Windows, use `gradlew.bat`. Test reports appear in
`build/reports/tests/test/index.html`. Tests use Kotest `FunSpec`, property
arbitraries, and the JUnit Platform. `Arb.linkedList(elementArb, size)` in test
sources is reusable for future tests and supports nullable element generators.

## Continuous integration

The `CI` workflow (`.github/workflows/ci.yml`) builds and runs tests with JDK 25
and the Gradle wrapper on pushes, pull requests, and manual dispatch.

A live GitHub Actions status badge is pending: this checkout has no Git remote,
so its GitHub owner and repository cannot yet be determined. Once those are
known, use GitHub's status badge for `.github/workflows/ci.yml` here.

## License and attribution

The repository's [LICENSE.md](LICENSE.md) contains the BSD 3-Clause License,
with copyright (c) 2026 Sebastian Raaphorst. The book and its original material remain
attributed to Eric Lippert and their respective rights holders; this project's
license does not purport to relicense the book.
