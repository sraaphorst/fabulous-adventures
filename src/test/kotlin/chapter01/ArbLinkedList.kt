package org.vorpal.chapter01

import io.kotest.property.Arb
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map

/**
 * Generates persistent lists in traversal order from Kotest's standard list arbitrary.
 *
 * [size] is inclusive; its default permits empty and nonempty lists. Nullable values
 * are supported when [elementArb] generates them. Mapping preserves the underlying
 * generator's edge cases and shrink tree, including size constraints.
 */
fun <T> Arb.Companion.linkedList(
    elementArb: Arb<T>,
    size: IntRange = 0..100,
): Arb<LinkedList<T>> =
    Arb.list(elementArb, size).map { values ->
        values.asReversed().fold(LinkedList.Empty as LinkedList<T>) { acc, value ->
            acc.push(value)
        }
    }
