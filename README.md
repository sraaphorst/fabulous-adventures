# Fabulous Adventures in Data Structures and Algorithms

[![CI](https://github.com/sraaphorst/fabulous-adventures/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/sraaphorst/fabulous-adventures/actions/workflows/ci.yml)

An independent educational project exploring Eric Lippert's
[*Fabulous Adventures in Data Structures and Algorithms*](https://www.manning.com/books/fabulous-adventures-in-data-structures-and-algorithms),
published by Manning. The book uses C#; we work through its ideas in Kotlin.
This is not an official companion repository.

Sebastian and ℤ are studying the algorithms together, with OpenAI Codex helping with
review, documentation, and tests. This is an exercise in exploring the data structure
implementations and algorithms, with an eye toward learning useful results for eventual
inclusion in Kosmos, our Kotlin mathematics library. Kosmos is not a dependency, and
migration is a separate decision.

## Objectives

- Understand correctness, invariants, complexity, and mathematical connections.
- Compare faithful translations with idiomatic functional Kotlin.
- Explore immutable and persistent structures, folds, and algebraic properties.
- Use Kotest examples and properties, including independent reference comparisons.
- Evaluate useful results for eventual inclusion in Kosmos, our Kotlin mathematics
  library. Kosmos is not a dependency, and migration is a separate decision.

## Current progress

### Chapter 1: Linked Lists

`LinkedList`, a covariant persistent singly linked
list with `Empty` and `Cons`, constant-time structurally sharing `push`, and a
stack-safe `foldLeft`. Implemented operations include `size`, `filter`, `map`,
`reverse`, `count`, short-circuiting `contains` (including custom equality and `in`
syntax), emptiness queries, and string rendering. Strings include a space after
every element; the empty list renders as an empty string.

### Chapter 2: Stacks and Queues

`ImStack`, a covariant sealed stack with empty and
nonempty cases, structurally sharing `push`, and nonempty-only `peek` and `pop`
properties. Iteration and reversal are stack safe; reversal preserves the known
empty or nonempty return type.

`ImQueue`, a persistent FIFO queue built from enqueue and dequeue stacks.
Nonempty queues expose `peek` and `dequeue`, and enqueue extensions append new
values. When the dequeue stack is exhausted, the enqueue stack is reversed to
restore FIFO order. Enqueue takes O(1) time; dequeue takes amortized O(1) time
along a linear history, with O(n) transfers. Branching from an old version or
repeatedly reading its `dequeue` can repeat a transfer. Iteration is stack safe
and follows FIFO order.

`MutQueue`, a mutable FIFO wrapper around `ImQueue`, replaces its backing
immutable version on enqueue and dequeue. It provides `enqueue`, `dequeue`, and
`peek`; the latter two throw `NoSuchElementException` when empty. `asImmutable()`
returns the current immutable snapshot in O(1), while `ImQueue.asMutable()`
creates an independent wrapper in O(1), sharing the immutable structure.
Snapshots and iterators retain their contents after subsequent wrapper mutations.
Element objects remain shared, and the wrapper is not thread-safe.

### Notes

The immutable structures have reusable Kotest arbitraries. All structures have
`FunSpec` suites with unit and property-based tests, independent reference
comparisons, and large-input stack-safety coverage. Tests also verify persistence,
snapshot stability, and independence of mutable wrappers. Generated equality and hashing
recurse through stack/list tails and can overflow on very deep structures, as can
the generated stack and queue string rendering. Queue equality compares its
two-stack representation rather than only its FIFO contents.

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
arbitraries, and the JUnit Platform. Test sources provide reusable
`Arb.linkedList(elementArb, size)`, `Arb.imStack(elementArb, size)`, and
`Arb.imQueue(elementArb, size)` generators, each supporting configurable size
ranges and nullable element generators. Mutable queue properties reuse the
immutable queue arbitrary to exercise different initial stack representations.

## Continuous integration

The `CI` workflow (`.github/workflows/ci.yml`) builds and runs tests with JDK 25
and the Gradle wrapper on pushes, pull requests, and manual dispatch.

## License and attribution

The repository's [LICENSE.md](LICENSE.md) contains the BSD 3-Clause License,
with copyright (c) 2026 Sebastian Raaphorst. The book and its original material remain
attributed to Eric Lippert and their respective rights holders; this project's
license does not purport to relicense the book.
