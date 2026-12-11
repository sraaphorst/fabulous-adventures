package org.vorpal.chapter02

import io.kotest.property.Arb
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map

/**
 * Generates stacks from Kotest lists, preserving their order from top to bottom.
 * [size] is inclusive and defaults to permitting both empty and nonempty stacks.
 * Nullable elements are supported when [elementArb] generates them. Mapping retains
 * the underlying list arbitrary's edge cases and shrinking support.
 */
fun <T> Arb.Companion.imStack(
    elementArb: Arb<T>,
    size: IntRange = 0..100,
): Arb<ImStack<T>> =
    Arb.list(elementArb, size).map { values ->
        values.asReversed().fold<T, ImStack<T>>(ImStack.Empty) { acc, value ->
            acc.push(value)
        }
    }
