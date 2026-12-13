package org.vorpal.chapter02

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.orNull
import io.kotest.property.checkAll

class MutQueueSpec : FunSpec({
    test("default empty construction and failed reads leave the snapshot unchanged") {
        val queue = MutQueue<Int>()
        val empty = queue.asImmutable()
        (empty === ImQueue.Empty) shouldBe true
        queue.toList() shouldBe emptyList()
        repeat(2) {
            shouldThrow<NoSuchElementException> { queue.peek() }
            shouldThrow<NoSuchElementException> { queue.dequeue() }
            (queue.asImmutable() === empty) shouldBe true
        }
        queue.enqueue(7)
        queue.peek() shouldBe 7
        queue.dequeue() shouldBe 7
        (queue.asImmutable() === ImQueue.Empty) shouldBe true
    }

    test("enqueue peek and dequeue follow FIFO across transfers and reuse") {
        val queue = MutQueue<Int>()
        queue.enqueue(1)
        queue.enqueue(2)
        queue.enqueue(3)
        val beforePeek = queue.asImmutable()
        repeat(2) { queue.peek() shouldBe 1 }
        (queue.asImmutable() === beforePeek) shouldBe true
        queue.dequeue() shouldBe 1
        queue.enqueue(4)
        queue.dequeue() shouldBe 2
        queue.dequeue() shouldBe 3
        queue.dequeue() shouldBe 4
        shouldThrow<NoSuchElementException> { queue.dequeue() }
        queue.enqueue(5)
        queue.dequeue() shouldBe 5
    }

    test("nullable elements are successfully returned rather than treated as empty") {
        val queue = MutQueue<String?>()
        queue.enqueue(null)
        queue.enqueue("eel")
        queue.peek() shouldBe null
        queue.dequeue() shouldBe null
        queue.peek() shouldBe "eel"
        queue.dequeue() shouldBe "eel"
        shouldThrow<NoSuchElementException> { queue.peek() }
    }

    test("immutable snapshots are exact shared versions and survive mutations") {
        val source = ImQueue.Empty.enqueue(1).enqueue(2).enqueue(3)
        val queue = MutQueue(source)
        (queue.asImmutable() === source) shouldBe true
        (queue.asImmutable() === queue.asImmutable()) shouldBe true
        queue.dequeue() shouldBe 1
        val afterRemoval = queue.asImmutable()
        queue.enqueue(4)
        source.toList() shouldBe listOf(1, 2, 3)
        afterRemoval.toList() shouldBe listOf(2, 3)
        queue.toList() shouldBe listOf(2, 3, 4)
    }

    test("asMutable handles empty snapshots and each call creates an independent wrapper") {
        val empty: ImQueue<Int> = ImQueue.Empty
        val first = empty.asMutable()
        val second = empty.asMutable()
        (first === second) shouldBe false
        (first.asImmutable() === empty) shouldBe true
        first.enqueue(1)
        second.toList() shouldBe emptyList()
        second.enqueue(2)
        first.toList() shouldBe listOf(1)
        second.toList() shouldBe listOf(2)
        (empty === ImQueue.Empty) shouldBe true
    }

    test("asMutable preserves arbitrary FIFO contents and supports independent branches") {
        checkAll(Arb.imQueue(Arb.int().orNull(), 0..50)) { source ->
            val expected = source.toList()
            val first = source.asMutable()
            val second = source.asMutable()
            (first === second) shouldBe false
            (first.asImmutable() === source) shouldBe true
            (second.asImmutable() === source) shouldBe true
            first.toList() shouldBe expected
            first.enqueue(null)
            first.toList() shouldBe expected + null
            if (expected.isNotEmpty()) {
                second.dequeue() shouldBe expected.first()
                second.toList() shouldBe expected.drop(1)
            } else {
                shouldThrow<NoSuchElementException> { second.dequeue() }
            }
            source.toList() shouldBe expected
            first.toList() shouldBe expected + null
        }
    }

    test("mixed mutation histories agree with a standard list and preserve old snapshots") {
        checkAll(Arb.imQueue(Arb.int().orNull(), 0..20), Arb.list(Arb.int(-50..50), 0..100)) { initial, operations ->
            val queue = initial.asMutable()
            var model = initial.toList()
            val history = mutableListOf<Pair<ImQueue<Int?>, List<Int?>>>()
            for (operation in operations) {
                history.add(queue.asImmutable() to model)
                when {
                    operation >= 0 -> {
                        val value = operation.takeUnless { it == 0 }
                        queue.enqueue(value)
                        model = model + value
                    }
                    operation % 2 == 0 -> {
                        val snapshot = queue.asImmutable()
                        if (model.isEmpty()) {
                            shouldThrow<NoSuchElementException> { queue.peek() }
                        } else {
                            queue.peek() shouldBe model.first()
                        }
                        (queue.asImmutable() === snapshot) shouldBe true
                    }
                    else -> {
                        if (model.isEmpty()) {
                            val snapshot = queue.asImmutable()
                            shouldThrow<NoSuchElementException> { queue.dequeue() }
                            (queue.asImmutable() === snapshot) shouldBe true
                        } else {
                            queue.dequeue() shouldBe model.first()
                            model = model.drop(1)
                        }
                    }
                }
                queue.toList() shouldBe model
            }
            for ((snapshot, values) in history) snapshot.toList() shouldBe values
        }
    }

    test("iterators capture their version at creation even before consumption") {
        val queue = MutQueue<Int>()
        val emptyIterator = queue.iterator()
        repeat(4) { queue.enqueue(it) }
        val first = queue.iterator()
        val second = queue.iterator()
        queue.dequeue() shouldBe 0
        queue.enqueue(4)
        emptyIterator.hasNext() shouldBe false
        shouldThrow<NoSuchElementException> { emptyIterator.next() }
        repeat(2) { first.hasNext() shouldBe true }
        first.next() shouldBe 0
        second.next() shouldBe 0
        first.asSequence().toList() shouldBe listOf(1, 2, 3)
        queue.dequeue() shouldBe 1
        second.asSequence().toList() shouldBe listOf(1, 2, 3)
        first.hasNext() shouldBe false
        shouldThrow<NoSuchElementException> { first.next() }
        queue.toList() shouldBe listOf(2, 3, 4)
    }

    test("conversion shares mutable elements without sharing wrapper state") {
        val element = mutableListOf("monocle")
        val source = ImQueue.Empty.enqueue(element)
        val queue = source.asMutable()
        (queue.peek() === element) shouldBe true
        (queue.asImmutable() === source) shouldBe true
        element.add("tea")
        source.peek shouldBe listOf("monocle", "tea")
        (queue.dequeue() === element) shouldBe true
        (queue.asImmutable() === ImQueue.Empty) shouldBe true
        (source.peek === element) shouldBe true
    }

    test("a hundred thousand mutations and snapshot traversal remain stack safe") {
        val n = 100_000
        val queue = MutQueue<Int>()
        repeat(n) { queue.enqueue(it) }
        val snapshot = queue.asImmutable()
        val iterator = queue.iterator()
        // Compare values only, avoiding recursive queue equality, hashing, and rendering.
        for (expected in 0 until n) queue.dequeue() shouldBe expected
        (queue.asImmutable() === ImQueue.Empty) shouldBe true
        snapshot.toList() shouldBe (0 until n).toList()
        iterator.asSequence().toList() shouldBe (0 until n).toList()
    }
})
