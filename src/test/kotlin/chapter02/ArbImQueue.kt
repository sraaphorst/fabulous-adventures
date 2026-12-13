package org.vorpal.chapter02

import io.kotest.property.Arb
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list

/**
 * Generates queues with inclusive [size] bounds, using [elementArb] for values.
 * The default permits empty and nonempty queues; nullable element arbitraries work.
 *
 * Combines a standard list arbitrary with a split selector, retaining their shrinking
 * support. List order is FIFO order. Nonempty queues vary the nonempty dequeue prefix
 * and enqueue suffix, exercising multiple representations of the same logical order.
 */
fun <T> Arb.Companion.imQueue(
    elementArb: Arb<T>,
    size: IntRange = 0..100,
): Arb<ImQueue<T>> =
    Arb.bind(Arb.list(elementArb, size), Arb.int(0..Int.MAX_VALUE)) { values, splitSelector ->
        if (values.isEmpty()) {
            ImQueue.Empty
        } else {
            val split = 1 + splitSelector % values.size
            val dequeues = (split - 2 downTo 0).fold(ImStack.ImmutableStack(values[split - 1])) { acc, index ->
                acc.push(values[index])
            }
            val enqueues = values.drop(split).fold<T, ImStack<T>>(ImStack.Empty) { acc, value ->
                acc.push(value)
            }
            ImQueue.ImmutableQueue(enqueues, dequeues)
        }
    }
