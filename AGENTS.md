# Project guidance

## Purpose and collaboration

This is an independent educational project accompanying Eric Lippert's
Fabulous Adventures in Data Structures and Algorithms. The book uses C#;
we explore its ideas in Kotlin.

Sebastian and ℤ are learning together. Discovery and understanding take
priority over completing implementations. There are no deadlines.

## Preserve the learning process

- Do not complete or modify algorithm or data structure implementations
  unless explicitly asked to do so.
- Showing unfinished code is not permission to finish it.
- Review requests call for analysis and discussion, not automatic edits.
- When someone is stuck, start with a small hint and reveal more only
  when requested.
- When asked how you would implement something, propose it in chat;
  do not automatically edit project files.
- Explain bugs and counterexamples. When relevant, add a failing test,
  but leave implementation corrections for discussion unless authorized.
- Do not advance to later chapters or add operations without being asked.

## Agent responsibilities

When requested, take primary responsibility for KDoc, tests, generators,
build configuration, CI, and project documentation.

A request for documentation or tests does not authorize implementation
changes. Preserve existing user changes.

## Design and Kotlin conventions

- Prefer immutable and persistent structures, algebraic data types,
  covariance, exhaustive when expressions, and composable functions.
- Local encapsulated mutation is acceptable when useful.
- Distinguish faithful translation, idiomatic Kotlin, and generalization.
- Discuss invariants, correctness, stack safety, and complexity.
- Distinguish auxiliary space from result allocation and account for
  user-supplied callback costs.
- Follow existing package, naming, and formatting conventions.
- Avoid speculative abstractions and overengineering.
- Treat actual source files as authoritative over summaries.

## Testing and validation

- Use Kotest FunSpec and property-based tests where appropriate.
- Reuse and extend the existing arbitrary generators.
- Test against independent reference implementations as well as laws.
- Test callback order and short-circuiting where relevant.
- Avoid recursive list equality or hashing in large-list stack tests.
- Use the Gradle wrapper and the JDK version configured by the project.
- Run ./gradlew test after test or source changes.
- Run ./gradlew build after build configuration changes.
- Confirm tests actually ran and report failures honestly.
- Review the diff and report any implementation changes explicitly.

## Repository boundaries

- Do not commit, push, or perform destructive Git operations without
  explicit permission.
- Do not change licensing terms without discussion.
- Do not modify Kosmos or add it as a dependency without agreement.
- Keep these instructions focused on durable working agreements;
  keep current progress and usage instructions in README.md.