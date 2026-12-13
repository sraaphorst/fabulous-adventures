package org.vorpal.chapter02

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.orNull
import io.kotest.property.checkAll

private fun <T> List<T>.stack(): ImStack<T> =
    asReversed().fold<T, ImStack<T>>(ImStack.Empty) { acc, value -> acc.push(value) }

class ImStackSpec : FunSpec({
    test("empty stack semantics and exhausted iterator contract") {
        val empty: ImStack<Int> = ImStack.Empty
        empty.isEmpty shouldBe true
        empty.isNotEmpty shouldBe false
        empty.toList() shouldBe emptyList()
        val iterator = empty.iterator()
        iterator.hasNext() shouldBe false
        shouldThrow<NoSuchElementException> { iterator.next() }
        iterator.hasNext() shouldBe false
        shouldThrow<NoSuchElementException> { iterator.next() }
    }

    test("default pop property creates a singleton") {
        val singleton = ImStack.ImmutableStack(7)
        singleton.isEmpty shouldBe false
        singleton.isNotEmpty shouldBe true
        singleton.peek shouldBe 7
        singleton.peek shouldBe 7
        val named = ImStack.ImmutableStack(peek = 8, pop = singleton)
        named.peek shouldBe 8
        (named.pop === singleton) shouldBe true
        (named.pop === named.pop) shouldBe true
        named.toList() shouldBe listOf(8, 7)
        (singleton.pop === ImStack.Empty) shouldBe true
        singleton.toList() shouldBe listOf(7)
    }

    test("push on either case is statically nonempty and shares its tail") {
        val first: ImStack.ImmutableStack<Int> = ImStack.Empty.push(1)
        val general: ImStack<Int> = first
        val second: ImStack.ImmutableStack<Int> = general.push(2)
        (first.pop === ImStack.Empty) shouldBe true
        (second.pop === first) shouldBe true
        second.peek shouldBe 2
        second.toList() shouldBe listOf(2, 1)
        first.toList() shouldBe listOf(1)
        val branch = general.push(3)
        (branch.pop === first) shouldBe true
        branch.toList() shouldBe listOf(3, 1)
        second.toList() shouldBe listOf(2, 1)
    }

    test("covariance and extension push permit widening the element type") {
        val ints: ImStack<Int> = ImStack.Empty.push(1)
        val numbers: ImStack<Number> = ints
        val wider: ImStack.ImmutableStack<Number> = ints.push(2.5)
        (numbers === ints) shouldBe true
        (wider.pop === ints) shouldBe true
        wider.toList() shouldBe listOf<Number>(2.5, 1)
    }

    test("nullable top differs from an empty stack") {
        val singleton: ImStack.ImmutableStack<String?> = ImStack.Empty.push(null)
        singleton.isNotEmpty shouldBe true
        singleton.peek shouldBe null
        (singleton.pop === ImStack.Empty) shouldBe true
        singleton.push("eel").toList() shouldBe listOf("eel", null)
    }

    test("iteration agrees with standard lists in top to bottom order") {
        checkAll(Arb.list(Arb.int().orNull(), 0..100)) { values ->
            val stack = values.stack()
            stack.toList() shouldBe values
            val visits = mutableListOf<Int?>()
            for (value in stack) visits.add(value)
            visits shouldBe values
            stack.isEmpty shouldBe values.isEmpty()
            stack.isNotEmpty shouldBe values.isNotEmpty()
        }
    }

    test("push and pop agree with a standard list model") {
        checkAll(Arb.imStack(Arb.int().orNull()), Arb.int().orNull()) { stack, value ->
            val before = stack.toList()
            val pushed = stack.push(value)
            pushed.peek shouldBe value
            (pushed.pop === stack) shouldBe true
            pushed.toList() shouldBe listOf(value) + before
            stack.toList() shouldBe before
        }
    }

    test("successive pops reverse insertion order and end at the empty singleton") {
        checkAll(Arb.list(Arb.int().orNull(), 0..100)) { inserted ->
            var current: ImStack<Int?> = inserted.fold<Int?, ImStack<Int?>>(ImStack.Empty) { acc, value ->
                acc.push(value)
            }
            val removed = mutableListOf<Int?>()
            while (current is ImStack.ImmutableStack) {
                removed.add(current.peek)
                current = current.pop
            }
            removed shouldBe inserted.reversed()
            (current === ImStack.Empty) shouldBe true
        }
    }

    test("iterators are independent and repeated hasNext does not consume values") {
        val stack = listOf(3, 2, 1).stack()
        val first = stack.iterator()
        val second = stack.iterator()
        repeat(3) { first.hasNext() shouldBe true }
        first.next() shouldBe 3
        first.next() shouldBe 2
        second.next() shouldBe 3
        first.hasNext() shouldBe true
        second.next() shouldBe 2
        second.next() shouldBe 1
        second.hasNext() shouldBe false
        first.next() shouldBe 1
        first.hasNext() shouldBe false
        shouldThrow<NoSuchElementException> { first.next() }
        shouldThrow<NoSuchElementException> { first.next() }
        first.hasNext() shouldBe false
        stack.toList() shouldBe listOf(3, 2, 1)
    }

    test("structural equality and hashing agree for separately allocated small stacks") {
        checkAll(Arb.list(Arb.int().orNull(), 0..60)) { values ->
            val first = values.stack()
            val second = values.stack()
            (first == second) shouldBe true
            first.hashCode() shouldBe second.hashCode()
            (first == values.plus(42).stack()) shouldBe false
        }
        (listOf(1, 2).stack() == listOf(2, 1).stack()) shouldBe false
    }

    test("stack arbitrary respects inclusive empty singleton and nonempty ranges") {
        checkAll(Arb.imStack(Arb.int(), 0..0)) { stack ->
            (stack === ImStack.Empty) shouldBe true
        }
        checkAll(Arb.imStack(Arb.int().orNull(), 1..1)) { stack ->
            stack.toList().size shouldBe 1
            stack.isNotEmpty shouldBe true
        }
        checkAll(Arb.imStack(Arb.int().orNull(), 3..12)) { stack ->
            (stack.toList().size in 3..12) shouldBe true
        }
    }

    test("reverse preserves empty and nonempty return types without duplicating the top") {
        val empty: ImStack.Empty = ImStack.Empty.reverse()
        (empty === ImStack.Empty) shouldBe true
        val general: ImStack<Int> = ImStack.Empty
        (general.reverse() === ImStack.Empty) shouldBe true
        val singleton = ImStack.Empty.push(7)
        val reversed: ImStack.ImmutableStack<Int> = singleton.reverse()
        reversed.toList() shouldBe listOf(7)
        (reversed.pop === ImStack.Empty) shouldBe true
        val element = Any()
        (ImStack.Empty.push(element).reverse().peek === element) shouldBe true
    }

    test("reverse agrees with standard lists and is an involution including nulls") {
        checkAll(Arb.list(Arb.int().orNull(), 0..100)) { values ->
            val stack = values.stack()
            stack.reverse().toList() shouldBe values.reversed()
            stack.reverse().reverse().toList() shouldBe values
            stack.toList() shouldBe values
        }
    }

    test("reverse is stack safe for a hundred thousand elements") {
        val n = 100_000
        var stack: ImStack<Int> = ImStack.Empty
        repeat(n) { stack = stack.push(it) }
        val reversed = stack.reverse()
        reversed.toList() shouldBe (0 until n).toList()
        reversed.reverse().toList() shouldBe (n - 1 downTo 0).toList()
    }

    test("a hundred thousand pushes iteration and pops remain stack safe") {
        val n = 100_000
        var stack: ImStack<Int> = ImStack.Empty
        repeat(n) { stack = stack.push(it) }
        // Compare individual values; never recursively compare, hash, or render deep stacks.
        val iterator = stack.iterator()
        for (expected in n - 1 downTo 0) {
            iterator.hasNext() shouldBe true
            iterator.next() shouldBe expected
        }
        iterator.hasNext() shouldBe false
        shouldThrow<NoSuchElementException> { iterator.next() }
        var remaining = stack
        var expected = n - 1
        while (remaining is ImStack.ImmutableStack) {
            remaining.peek shouldBe expected--
            remaining = remaining.pop
        }
        expected shouldBe -1
        (remaining === ImStack.Empty) shouldBe true
        stack.isNotEmpty shouldBe true
    }
})
