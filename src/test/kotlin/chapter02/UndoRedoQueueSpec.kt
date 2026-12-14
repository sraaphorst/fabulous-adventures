package org.vorpal.chapter02

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.orNull
import io.kotest.property.checkAll

class UndoRedoQueueSpec : FunSpec({
    test("new queue is empty and all unavailable operations preserve its history") {
        val queue = UndoRedoQueue<Int>()
        repeat(2) {
            queue.isEmpty shouldBe true
            queue.canUndo shouldBe false
            queue.canRedo shouldBe false
            queue.toList() shouldBe emptyList()
            shouldThrow<NoSuchElementException> { queue.peek() }
            shouldThrow<NoSuchElementException> { queue.dequeue() }
            shouldThrow<NoSuchElementException> { queue.undo() }
            shouldThrow<NoSuchElementException> { queue.redo() }
        }
        queue.isEmpty shouldBe true
        queue.canUndo shouldBe false
        queue.canRedo shouldBe false
    }

    test("FIFO mutations and their complete undo redo history include empty versions") {
        val queue = UndoRedoQueue<String>()
        queue.enqueue("A")
        queue.enqueue("B")
        queue.peek() shouldBe "A"
        queue.dequeue() shouldBe "A"
        queue.toList() shouldBe listOf("B")
        queue.undo()
        queue.toList() shouldBe listOf("A", "B")
        queue.undo()
        queue.toList() shouldBe listOf("A")
        queue.undo()
        queue.isEmpty shouldBe true
        queue.canUndo shouldBe false
        queue.canRedo shouldBe true
        queue.redo()
        queue.toList() shouldBe listOf("A")
        queue.redo()
        queue.toList() shouldBe listOf("A", "B")
        queue.redo()
        queue.toList() shouldBe listOf("B")
        queue.canRedo shouldBe false
        queue.dequeue() shouldBe "B"
        queue.isEmpty shouldBe true
        queue.canUndo shouldBe true
        queue.undo()
        queue.toList() shouldBe listOf("B")
        queue.redo()
        queue.isEmpty shouldBe true
    }

    test("enqueue after undo discards the abandoned redo branch") {
        val queue = UndoRedoQueue<Int>()
        queue.enqueue(1)
        queue.enqueue(2)
        queue.undo()
        queue.enqueue(3)
        queue.toList() shouldBe listOf(1, 3)
        queue.canRedo shouldBe false
        shouldThrow<NoSuchElementException> { queue.redo() }
        queue.undo()
        queue.toList() shouldBe listOf(1)
        queue.redo()
        queue.toList() shouldBe listOf(1, 3)
    }

    test("successful dequeue after undo also discards redo") {
        val queue = UndoRedoQueue<Int>()
        queue.enqueue(1)
        queue.enqueue(2)
        queue.undo()
        queue.canRedo shouldBe true
        queue.dequeue() shouldBe 1
        queue.isEmpty shouldBe true
        queue.canRedo shouldBe false
        shouldThrow<NoSuchElementException> { queue.redo() }
        queue.undo()
        queue.toList() shouldBe listOf(1)
    }

    test("reads preserve redo and failed operations preserve remaining history") {
        val queue = UndoRedoQueue<Int>()
        queue.enqueue(1)
        shouldThrow<NoSuchElementException> { queue.redo() }
        queue.undo()
        repeat(2) {
            shouldThrow<NoSuchElementException> { queue.peek() }
            shouldThrow<NoSuchElementException> { queue.dequeue() }
            shouldThrow<NoSuchElementException> { queue.undo() }
            queue.toList() shouldBe emptyList()
            queue.canRedo shouldBe true
        }
        queue.redo()
        queue.enqueue(2)
        queue.undo()
        repeat(2) {
            queue.peek() shouldBe 1
            queue.toList() shouldBe listOf(1)
            queue.isEmpty shouldBe false
            queue.canUndo shouldBe true
            queue.canRedo shouldBe true
        }
        queue.redo()
        queue.toList() shouldBe listOf(1, 2)
        queue.undo()
        queue.undo()
        queue.isEmpty shouldBe true
        queue.canUndo shouldBe false
    }

    test("nulls and duplicate values have normal FIFO and history behavior") {
        val queue = UndoRedoQueue<Int?>()
        queue.enqueue(null)
        queue.enqueue(7)
        queue.enqueue(7)
        queue.peek() shouldBe null
        queue.dequeue() shouldBe null
        queue.dequeue() shouldBe 7
        queue.undo()
        queue.toList() shouldBe listOf(7, 7)
        queue.undo()
        queue.toList() shouldBe listOf(null, 7, 7)
        queue.redo()
        queue.toList() shouldBe listOf(7, 7)
    }

    test("iterators retain their original versions across mutations undo and redo") {
        val queue = UndoRedoQueue<Int>()
        val emptyIterator = queue.iterator()
        queue.enqueue(1)
        queue.enqueue(2)
        queue.enqueue(3)
        val first = queue.iterator()
        val second = queue.iterator()
        queue.dequeue() shouldBe 1
        queue.undo()
        queue.redo()
        queue.enqueue(4)
        emptyIterator.hasNext() shouldBe false
        shouldThrow<NoSuchElementException> { emptyIterator.next() }
        repeat(2) { first.hasNext() shouldBe true }
        first.next() shouldBe 1
        second.next() shouldBe 1
        first.asSequence().toList() shouldBe listOf(2, 3)
        second.asSequence().toList() shouldBe listOf(2, 3)
        first.hasNext() shouldBe false
        shouldThrow<NoSuchElementException> { first.next() }
        shouldThrow<NoSuchElementException> { first.next() }
        queue.toList() shouldBe listOf(2, 3, 4)
    }

    test("undo restores stored element references rather than deep copies") {
        val element = mutableListOf("monocle")
        val queue = UndoRedoQueue<MutableList<String>>()
        queue.enqueue(element)
        (queue.dequeue() === element) shouldBe true
        element.add("tea")
        queue.undo()
        (queue.peek() === element) shouldBe true
        queue.peek() shouldBe listOf("monocle", "tea")
    }

    test("generated operations agree with an independent queue timeline and cursor") {
        checkAll(Arb.undoRedoQueueActions(Arb.int(-5..5).orNull(), 0..150)) { actions ->
            val queue = UndoRedoQueue<Int?>()
            var timeline: List<List<Int?>> = listOf(emptyList())
            var cursor = 0
            for (action in actions) {
                val current = timeline[cursor]
                when (action) {
                    is UndoRedoQueueAction.Enqueue -> {
                        queue.enqueue(action.value)
                        timeline = timeline.take(cursor + 1) + listOf(current + action.value)
                        cursor++
                    }
                    UndoRedoQueueAction.Dequeue -> {
                        if (current.isEmpty()) {
                            shouldThrow<NoSuchElementException> { queue.dequeue() }
                        } else {
                            queue.dequeue() shouldBe current.first()
                            timeline = timeline.take(cursor + 1) + listOf(current.drop(1))
                            cursor++
                        }
                    }
                    UndoRedoQueueAction.Peek -> {
                        if (current.isEmpty()) shouldThrow<NoSuchElementException> { queue.peek() }
                        else queue.peek() shouldBe current.first()
                    }
                    UndoRedoQueueAction.Undo -> {
                        if (cursor == 0) shouldThrow<NoSuchElementException> { queue.undo() }
                        else { queue.undo(); cursor-- }
                    }
                    UndoRedoQueueAction.Redo -> {
                        if (cursor == timeline.lastIndex) shouldThrow<NoSuchElementException> { queue.redo() }
                        else { queue.redo(); cursor++ }
                    }
                }
                queue.toList() shouldBe timeline[cursor]
                queue.isEmpty shouldBe timeline[cursor].isEmpty()
                queue.canUndo shouldBe (cursor > 0)
                queue.canRedo shouldBe (cursor < timeline.lastIndex)
            }
            // Inspect the complete surviving history, not only the final queue.
            while (cursor > 0) {
                queue.undo()
                cursor--
                queue.toList() shouldBe timeline[cursor]
            }
            queue.canUndo shouldBe false
            while (cursor < timeline.lastIndex) {
                queue.redo()
                cursor++
                queue.toList() shouldBe timeline[cursor]
            }
            queue.canRedo shouldBe false
        }
    }

    test("queue arbitrary supports empty histories and preserves generated histories on round trip") {
        checkAll(Arb.undoRedoQueue(Arb.int(), 0..0)) { queue ->
            queue.isEmpty shouldBe true
            queue.canUndo shouldBe false
            queue.canRedo shouldBe false
        }
        checkAll(Arb.undoRedoQueue(Arb.int().orNull(), 1..80)) { queue ->
            val current = queue.toList()
            val canUndo = queue.canUndo
            val canRedo = queue.canRedo
            queue.isEmpty shouldBe current.isEmpty()
            if (canUndo) {
                queue.undo()
                queue.redo()
                queue.toList() shouldBe current
                queue.canUndo shouldBe canUndo
                queue.canRedo shouldBe canRedo
            }
            if (canRedo) {
                queue.redo()
                queue.undo()
                queue.toList() shouldBe current
                queue.canUndo shouldBe canUndo
                queue.canRedo shouldBe canRedo
            }
        }
    }

    test("large queue histories remain stack safe through dequeue undo and redo") {
        val n = 100_000
        val queue = UndoRedoQueue<Int>()
        repeat(n) { queue.enqueue(it) }
        // Inspect element values; never compare, hash, or render the recursive histories.
        for (expected in 0 until n) queue.dequeue() shouldBe expected
        queue.isEmpty shouldBe true
        repeat(n) { queue.undo() }
        queue.toList() shouldBe (0 until n).toList()
        repeat(n) { queue.undo() }
        queue.isEmpty shouldBe true
        queue.canUndo shouldBe false
        repeat(n) { queue.redo() }
        queue.toList() shouldBe (0 until n).toList()
        repeat(n) { queue.redo() }
        queue.isEmpty shouldBe true
        queue.canRedo shouldBe false
    }
})
