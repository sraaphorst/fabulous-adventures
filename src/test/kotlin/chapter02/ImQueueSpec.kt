package org.vorpal.chapter02

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.orNull
import io.kotest.property.checkAll

// The interface is open and enqueue is currently defined only on its built-in cases.
private fun <T> ImQueue<T>.append(value: T): ImQueue.ImmutableQueue<T> = when (this) {
    ImQueue.Empty -> ImQueue.Empty.enqueue(value)
    is ImQueue.ImmutableQueue -> enqueue(value)
    else -> error("Unexpected queue implementation in test")
}

private fun <T> List<T>.queue(): ImQueue<T> =
    fold<T, ImQueue<T>>(ImQueue.Empty) { acc, value -> acc.append(value) }

// Removes values independently of queue iteration, observing the public properties.
private fun <T> ImQueue<T>.drain(): List<T> {
    val values = mutableListOf<T>()
    var current = this
    while (current is ImQueue.ImmutableQueue) {
        values.add(current.peek)
        current = current.dequeue
    }
    (current === ImQueue.Empty) shouldBe true
    return values
}

class ImQueueSpec : FunSpec({
    test("empty and singleton semantics including null elements") {
        val empty: ImQueue<Int?> = ImQueue.Empty
        empty.isEmpty shouldBe true
        empty.isNotEmpty shouldBe false
        empty.toList() shouldBe emptyList()
        val iterator = empty.iterator()
        iterator.hasNext() shouldBe false
        shouldThrow<NoSuchElementException> { iterator.next() }
        shouldThrow<NoSuchElementException> { iterator.next() }
        val singleton: ImQueue.ImmutableQueue<Int?> = ImQueue.Empty.enqueue(null)
        singleton.peek shouldBe null
        singleton.isEmpty shouldBe false
        singleton.isNotEmpty shouldBe true
        singleton.toList() shouldBe listOf(null)
        (singleton.dequeue === ImQueue.Empty) shouldBe true
        (singleton.enqueues === ImStack.Empty) shouldBe true
    }

    test("enqueue shares older stacks and the queue interface permits covariance") {
        val first = ImQueue.Empty.enqueue(1)
        val ints = first.enqueue(2)
        val numbers: ImQueue<Number> = ints
        val numberQueue = ImQueue.Empty.enqueue<Number>(1).enqueue(2)
        val wider = numberQueue.enqueue(3.5)
        (numbers === ints) shouldBe true
        (ints.dequeues === first.dequeues) shouldBe true
        ((ints.enqueues as ImStack.ImmutableStack).pop === first.enqueues) shouldBe true
        (wider.dequeues === numberQueue.dequeues) shouldBe true
        ((wider.enqueues as ImStack.ImmutableStack).pop === numberQueue.enqueues) shouldBe true
        wider.toList() shouldBe listOf<Number>(1, 2, 3.5)
        ints.toList() shouldBe listOf(1, 2)
        first.toList() shouldBe listOf(1)
    }

    test("dequeue shares the remaining older tail until transfer is needed") {
        val tail = ImStack.Empty.push(2).push(1)
        val pending = ImStack.Empty.push(3).push(4)
        val queue = ImQueue.ImmutableQueue(pending, tail)
        val result = queue.dequeue as ImQueue.ImmutableQueue
        (result.enqueues === pending) shouldBe true
        (result.dequeues === tail.pop) shouldBe true
        result.peek shouldBe 2
        result.toList() shouldBe listOf(2, 3, 4)
        val transferred = result.dequeue as ImQueue.ImmutableQueue
        (transferred.enqueues === ImStack.Empty) shouldBe true
        transferred.peek shouldBe 3
        transferred.toList() shouldBe listOf(3, 4)
        queue.toList() shouldBe listOf(1, 2, 3, 4)
    }

    test("FIFO iteration and dequeue agree with independently generated lists") {
        checkAll(Arb.list(Arb.int().orNull(), 0..100)) { values ->
            val queue = values.queue()
            queue.toList() shouldBe values
            queue.drain() shouldBe values
            queue.isEmpty shouldBe values.isEmpty()
            queue.isNotEmpty shouldBe values.isNotEmpty()
            queue.toList() shouldBe values
        }
    }

    test("every valid split between the stacks preserves FIFO order") {
        checkAll(Arb.list(Arb.int().orNull(), 1..25)) { values ->
            for (split in 1..values.size) {
                val front = values.take(split).asReversed().fold<Int?, ImStack<Int?>>(ImStack.Empty) { acc, value ->
                    acc.push(value)
                } as ImStack.ImmutableStack
                val back = values.drop(split).fold<Int?, ImStack<Int?>>(ImStack.Empty) { acc, value ->
                    acc.push(value)
                }
                val queue = ImQueue.ImmutableQueue(back, front)
                queue.peek shouldBe values.first()
                queue.toList() shouldBe values
                queue.drain() shouldBe values
            }
        }
    }

    test("mixed enqueue and dequeue histories agree with a standard list model") {
        checkAll(Arb.list(Arb.int(-100..100), 0..150)) { operations ->
            var queue: ImQueue<Int?> = ImQueue.Empty
            var model = emptyList<Int?>()
            val history = mutableListOf<Pair<ImQueue<Int?>, List<Int?>>>()
            for (operation in operations) {
                history.add(queue to model)
                if (operation < 0 && queue is ImQueue.ImmutableQueue) {
                    queue.peek shouldBe model.first()
                    queue = queue.dequeue
                    model = model.drop(1)
                } else {
                    val value = operation.takeUnless { it == 0 }
                    queue = queue.append(value)
                    model = model + value
                }
                queue.toList() shouldBe model
                queue.isEmpty shouldBe model.isEmpty()
            }
            // All previous versions must survive subsequent operations.
            for ((oldQueue, oldModel) in history) oldQueue.toList() shouldBe oldModel
            queue.drain() shouldBe model
        }
    }

    test("branching and repeated transfer leave the original version unchanged") {
        val original = ImQueue.Empty.enqueue(1).enqueue(2).enqueue(3)
        original.dequeue.toList() shouldBe listOf(2, 3)
        original.dequeue.toList() shouldBe listOf(2, 3)
        original.enqueue(4).drain() shouldBe listOf(1, 2, 3, 4)
        original.enqueue(5).drain() shouldBe listOf(1, 2, 3, 5)
        original.toList() shouldBe listOf(1, 2, 3)
    }

    test("iterators independently cross the dequeue to enqueue boundary") {
        val queue = ImQueue.ImmutableQueue(
            ImStack.Empty.push(3).push(4),
            ImStack.Empty.push(2).push(1),
        )
        val first = queue.iterator()
        val second = queue.iterator()
        repeat(3) { first.hasNext() shouldBe true }
        first.next() shouldBe 1
        first.next() shouldBe 2
        first.hasNext() shouldBe true
        first.hasNext() shouldBe true
        first.next() shouldBe 3
        second.next() shouldBe 1
        first.next() shouldBe 4
        first.hasNext() shouldBe false
        shouldThrow<NoSuchElementException> { first.next() }
        shouldThrow<NoSuchElementException> { first.next() }
        first.hasNext() shouldBe false
        listOf(second.next(), second.next(), second.next()) shouldBe listOf(2, 3, 4)
        second.hasNext() shouldBe false
        queue.toList() shouldBe listOf(1, 2, 3, 4)
    }

    test("equal small representations have structural equality and equal hashes") {
        checkAll(Arb.list(Arb.int().orNull(), 0..40)) { values ->
            val first = values.queue()
            val second = values.queue()
            (first == second) shouldBe true
            first.hashCode() shouldBe second.hashCode()
        }
    }

    test("queue arbitrary respects ranges and its FIFO invariant") {
        checkAll(Arb.imQueue(Arb.int().orNull(), 0..40)) { queue ->
            val values = queue.toList()
            (values.size in 0..40) shouldBe true
            queue.drain() shouldBe values
            queue.append(null).drain() shouldBe values + null
            if (queue is ImQueue.ImmutableQueue) queue.peek shouldBe values.first()
        }
        checkAll(Arb.imQueue(Arb.int(), 0..0)) { queue ->
            (queue === ImQueue.Empty) shouldBe true
        }
        checkAll(Arb.imQueue(Arb.int().orNull(), 1..1)) { queue ->
            queue.toList().size shouldBe 1
            queue.isNotEmpty shouldBe true
        }
        checkAll(Arb.imQueue(Arb.int(), 3..12)) { queue ->
            (queue.toList().size in 3..12) shouldBe true
        }
    }

    test("a hundred thousand elements transfer iterate and dequeue without recursion") {
        val n = 100_000
        var queue: ImQueue<Int> = ImQueue.Empty
        repeat(n) { queue = queue.append(it) }
        // Observe values, never recursively compare, hash, or render deep queues.
        queue.toList() shouldBe (0 until n).toList()
        queue.drain() shouldBe (0 until n).toList()
        queue.toList().size shouldBe n
    }
})
