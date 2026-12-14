package org.vorpal.chapter02

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.orNull
import io.kotest.property.checkAll

class UndoRedoSpec : FunSpec({
    test("initial state has no history and failed operations leave it unchanged") {
        val initial = Any()
        val history = UndoRedo(initial)
        repeat(2) {
            (history.state === initial) shouldBe true
            history.canUndo shouldBe false
            history.canRedo shouldBe false
            shouldThrow<NoSuchElementException> { history.undo() }
            shouldThrow<NoSuchElementException> { history.redo() }
        }
        (history.state === initial) shouldBe true
        history.canUndo shouldBe false
        history.canRedo shouldBe false
    }

    test("actions undo and redo restore states in order and return the restored state") {
        val history = UndoRedo("A")
        history.doAction("B")
        history.doAction("C")
        history.state shouldBe "C"
        history.canUndo shouldBe true
        history.canRedo shouldBe false
        history.undo() shouldBe "B"
        history.state shouldBe "B"
        history.canUndo shouldBe true
        history.canRedo shouldBe true
        history.undo() shouldBe "A"
        history.canUndo shouldBe false
        history.canRedo shouldBe true
        history.redo() shouldBe "B"
        history.state shouldBe "B"
        history.redo() shouldBe "C"
        history.state shouldBe "C"
        history.canUndo shouldBe true
        history.canRedo shouldBe false
    }

    test("new action after undo replaces the redo branch without losing earlier history") {
        val history = UndoRedo("A")
        history.doAction("B")
        history.doAction("C")
        history.undo() shouldBe "B"
        history.doAction("D")
        history.state shouldBe "D"
        history.canRedo shouldBe false
        shouldThrow<NoSuchElementException> { history.redo() }
        history.state shouldBe "D"
        history.undo() shouldBe "B"
        history.undo() shouldBe "A"
        history.redo() shouldBe "B"
        history.redo() shouldBe "D"
        history.canRedo shouldBe false
    }

    test("boundary failures preserve the available opposite history") {
        val history = UndoRedo(1)
        history.doAction(2)
        history.undo() shouldBe 1
        repeat(2) { shouldThrow<NoSuchElementException> { history.undo() } }
        history.state shouldBe 1
        history.canUndo shouldBe false
        history.canRedo shouldBe true
        history.redo() shouldBe 2
        repeat(2) { shouldThrow<NoSuchElementException> { history.redo() } }
        history.state shouldBe 2
        history.canUndo shouldBe true
        history.canRedo shouldBe false
        history.undo() shouldBe 1
    }

    test("null and equal successive states remain distinct history entries") {
        val history = UndoRedo<String?>(null)
        history.doAction(null)
        history.doAction("eel")
        history.doAction("eel")
        history.undo() shouldBe "eel"
        history.undo() shouldBe null
        history.canUndo shouldBe true
        history.undo() shouldBe null
        history.canUndo shouldBe false
        history.redo() shouldBe null
        history.redo() shouldBe "eel"
        history.redo() shouldBe "eel"
        history.canRedo shouldBe false
        // Even an equal new state is a new action and must discard redo history.
        history.undo() shouldBe "eel"
        history.doAction("eel")
        history.canRedo shouldBe false
    }

    test("history restores exact references and does not compare or copy state objects") {
        class State {
            override fun equals(other: Any?): Boolean = error("State equality must not be needed")
            override fun hashCode(): Int = error("State hashing must not be needed")
        }
        val first = State()
        val second = State()
        val history = UndoRedo(first)
        history.doAction(second)
        history.doAction(second)
        (history.undo() === second) shouldBe true
        (history.undo() === first) shouldBe true
        (history.redo() === second) shouldBe true
        (history.redo() === second) shouldBe true
    }

    test("generated action histories undo to the initial state and redo to the final state") {
        checkAll(Arb.int().orNull(), Arb.list(Arb.int(-5..5).orNull(), 0..100)) { initial, actions ->
            val history = UndoRedo(initial)
            actions.forEach { history.doAction(it) }
            val timeline = listOf(initial) + actions
            history.state shouldBe timeline.last()
            for (index in timeline.lastIndex - 1 downTo 0) {
                history.canUndo shouldBe true
                history.undo() shouldBe timeline[index]
                history.state shouldBe timeline[index]
            }
            history.canUndo shouldBe false
            shouldThrow<NoSuchElementException> { history.undo() }
            for (index in 1..timeline.lastIndex) {
                history.canRedo shouldBe true
                history.redo() shouldBe timeline[index]
                history.state shouldBe timeline[index]
            }
            history.canRedo shouldBe false
            history.state shouldBe timeline.last()
        }
    }

    test("mixed operations agree with an independent timeline and cursor model") {
        checkAll(Arb.int().orNull(), Arb.list(Arb.int(-20..20), 0..200)) { initial, operations ->
            val history = UndoRedo(initial)
            // One timeline and a cursor, rather than two stacks like the implementation.
            var timeline: List<Int?> = listOf(initial)
            var cursor = 0
            for (operation in operations) {
                when (operation % 4) {
                    0 -> {
                        if (cursor == 0) {
                            shouldThrow<NoSuchElementException> { history.undo() }
                        } else {
                            cursor--
                            history.undo() shouldBe timeline[cursor]
                        }
                    }
                    1 -> {
                        if (cursor == timeline.lastIndex) {
                            shouldThrow<NoSuchElementException> { history.redo() }
                        } else {
                            cursor++
                            history.redo() shouldBe timeline[cursor]
                        }
                    }
                    else -> {
                        val next = operation.takeUnless { it % 3 == 0 }
                        history.doAction(next)
                        timeline = timeline.take(cursor + 1) + next
                        cursor++
                    }
                }
                history.state shouldBe timeline[cursor]
                history.canUndo shouldBe (cursor > 0)
                history.canRedo shouldBe (cursor < timeline.lastIndex)
            }
            // Check the surviving history as well as the current observable state.
            while (cursor > 0) {
                cursor--
                history.undo() shouldBe timeline[cursor]
            }
            history.canUndo shouldBe false
            while (cursor < timeline.lastIndex) {
                cursor++
                history.redo() shouldBe timeline[cursor]
            }
            history.canRedo shouldBe false
        }
    }

    test("a hundred thousand actions undo and redo without recursive history traversal") {
        val n = 100_000
        val history = UndoRedo(0)
        for (value in 1..n) history.doAction(value)
        for (value in n - 1 downTo 0) history.undo() shouldBe value
        history.canUndo shouldBe false
        for (value in 1..n) history.redo() shouldBe value
        history.canRedo shouldBe false
        history.state shouldBe n
    }
})
