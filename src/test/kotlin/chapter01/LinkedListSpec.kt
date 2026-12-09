package org.vorpal.chapter01

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.property.Arb
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.orNull
import io.kotest.property.checkAll

private fun <T> List<T>.persistent(): LinkedList<T> =
    asReversed().fold<T, LinkedList<T>>(LinkedList.Empty) { acc, value -> acc.push(value) }

// Iterative observation avoids recursive Cons.equals/hashCode on large lists.
private fun <T> LinkedList<T>.values(): List<T> =
    foldLeft(mutableListOf()) { acc, value -> acc.apply { add(value) } }

class LinkedListSpec : FunSpec({
    test("empty list semantics and callback identities") {
        val empty: LinkedList<Int> = LinkedList.Empty
        empty.isEmpty shouldBe true
        empty.isNotEmpty shouldBe false
        empty.size() shouldBe 0
        (empty.reverse() === LinkedList.Empty) shouldBe true
        (empty.map { error("map callback on empty") } === LinkedList.Empty) shouldBe true
        (empty.filter { error("filter callback on empty") } === LinkedList.Empty) shouldBe true
        empty.count { error("count callback on empty") } shouldBe 0
        val seed = Any()
        (empty.foldLeft(seed) { _, _ -> error("fold callback on empty") } === seed) shouldBe true
        empty.toString() shouldBe ""
    }

    test("push prepends and shares the exact original tail") {
        val tail = listOf(2, 3).persistent()
        val result = tail.push(1) as LinkedList.Cons
        result.value shouldBe 1
        (result.tail === tail) shouldBe true
        result.values() shouldBe listOf(1, 2, 3)
        tail.values() shouldBe listOf(2, 3)
        result.isEmpty shouldBe false
        result.isNotEmpty shouldBe true
        val singleton = LinkedList.Empty.push(7) as LinkedList.Cons
        (singleton.tail === LinkedList.Empty) shouldBe true
        singleton.reverse().values() shouldBe listOf(7)
    }

    test("covariance permits widening and nullable elements") {
        val numbers: LinkedList<Number> = listOf(1, 2).persistent()
        numbers.push(3.5).values() shouldBe listOf(3.5, 1, 2)
        val nullable: LinkedList<Int?> = listOf(null, 1, null).persistent()
        nullable.values() shouldBe listOf(null, 1, null)
        nullable.reverse().values() shouldBe listOf(null, 1, null)
        nullable.filter { it == null }.values() shouldBe listOf(null, null)
        nullable.map { it?.toString() }.values() shouldBe listOf(null, "1", null)
        nullable.toString() shouldBe "null 1 null "
    }

    test("structural equality and hashing agree for separately allocated lists") {
        checkAll(Arb.list(Arb.int().orNull(), 0..60)) { values ->
            val first = values.persistent()
            val second = values.persistent()
            (first == second) shouldBe true
            first.hashCode() shouldBe second.hashCode()
            (first == values.plus(42).persistent()) shouldBe false
        }
        (listOf(1, 2).persistent() == listOf(2, 1).persistent()) shouldBe false
    }

    test("reversal agrees with standard lists and is an involution") {
        checkAll(Arb.list(Arb.int().orNull(), 0..100)) { values ->
            val linked = values.persistent()
            linked.reverse().values() shouldBe values.reversed()
            linked.reverse().reverse().values() shouldBe values
        }
    }

    test("fold visits elements left to right exactly once") {
        checkAll(Arb.list(Arb.int(), 0..100)) { values ->
            val linked = values.persistent()
            linked.foldLeft("start") { acc, value -> "($acc:$value)" } shouldBe
                values.fold("start") { acc, value -> "($acc:$value)" }
            linked.size() shouldBe values.size
            val visits = mutableListOf<Int>()
            linked.foldLeft(17L) { acc, value ->
                visits.add(value)
                acc - value.toLong()
            } shouldBe values.fold(17L) { acc, value -> acc - value.toLong() }
            visits shouldBe values
        }
    }

    test("map filter and count agree with standard lists and preserve callback order") {
        checkAll(Arb.list(Arb.int(), 0..100)) { values ->
            val linked = values.persistent()
            val mapVisits = mutableListOf<Int>()
            linked.map { mapVisits.add(it); "[$it]" }.values() shouldBe values.map { "[$it]" }
            mapVisits shouldBe values
            val filterVisits = mutableListOf<Int>()
            linked.filter { filterVisits.add(it); it % 2 == 0 }.values() shouldBe values.filter { it % 2 == 0 }
            filterVisits shouldBe values
            val countVisits = mutableListOf<Int>()
            linked.count { countVisits.add(it); it % 2 == 0 } shouldBe values.count { it % 2 == 0 }
            countVisits shouldBe values
            linked.filter { true }.values() shouldBe values
            linked.filter { false }.values() shouldBe emptyList()
        }
    }

    test("string rendering includes one trailing space per element") {
        listOf("a", "", "b c").persistent().toString() shouldBe "a  b c "
        checkAll(Arb.list(Arb.int().orNull(), 0..100)) { values ->
            values.persistent().toString() shouldBe values.joinToString("") { "$it " }
        }
    }

    test("linked list arbitrary supports inclusive ranges and nullable elements") {
        checkAll(Arb.linkedList(Arb.int().orNull(), 0..30)) { linked ->
            (linked.size() in 0..30) shouldBe true
            linked.reverse().values() shouldBe linked.values().reversed()
        }
        checkAll(Arb.linkedList(Arb.int(), 0..0)) { linked ->
            (linked === LinkedList.Empty) shouldBe true
        }
        checkAll(Arb.linkedList(Arb.int(), 3..3)) { linked -> linked.size() shouldBe 3 }
    }

    test("contains operator uses structural equality and handles empty lists and nulls") {
        val empty: LinkedList<Int?> = LinkedList.Empty
        (1 in empty) shouldBe false
        (null in empty) shouldBe false
        val linked = listOf(null, 2, 4, 2).persistent()
        (null in linked) shouldBe true
        (2 in linked) shouldBe true
        (4 in linked) shouldBe true
        (3 !in linked) shouldBe true
        data class Item(val id: Int)
        (Item(7) in listOf(Item(7)).persistent()) shouldBe true
    }

    test("contains agrees with standard list membership including nullable elements") {
        checkAll(Arb.list(Arb.int().orNull(), 0..100), Arb.int().orNull()) { values, target ->
            val linked = values.persistent()
            linked.contains(target) { element, sought -> element == sought } shouldBe values.contains(target)
            linked.contains(target) shouldBe values.contains(target)
        }
    }

    test("contains never compares on empty and stops immediately after the first match") {
        val empty: LinkedList<Int> = LinkedList.Empty
        empty.contains(1) { _, _ -> error("comparison on empty list") } shouldBe false
        val visits = mutableListOf<Int>()
        listOf(1, 2, 3, 2).persistent().contains(2) { element, sought ->
            check(visits.size < 2) { "comparison after the first match" }
            visits.add(element)
            element == sought
        } shouldBe true
        visits shouldBe listOf(1, 2)
        listOf(2, 3).persistent().contains(2) { element, sought ->
            check(element == 2) { "continued past a head match" }
            element == sought
        } shouldBe true
    }

    test("contains compares element first and target second in traversal order") {
        val comparisons = mutableListOf<Pair<Int, Int>>()
        listOf(1, 3, 5).persistent().contains(4) { element, sought ->
            comparisons.add(element to sought)
            element > sought
        } shouldBe true
        comparisons shouldBe listOf(1 to 4, 3 to 4, 5 to 4)
        comparisons.clear()
        listOf(1, 3, 5).persistent().contains(6) { element, sought ->
            comparisons.add(element to sought)
            element > sought
        } shouldBe false
        comparisons shouldBe listOf(1 to 6, 3 to 6, 5 to 6)
    }

    test("contains supports custom equality for strings and nullable elements") {
        listOf("eel", "monocle").persistent().contains("EEL") { element, sought ->
            element.equals(sought, ignoreCase = true)
        } shouldBe true
        listOf("eel").persistent().contains("cello") { element, sought ->
            element.equals(sought, ignoreCase = true)
        } shouldBe false
        listOf(null, "eel").persistent().contains(null) { element, sought ->
            element?.lowercase() == sought?.lowercase()
        } shouldBe true
    }

    test("contains remains stack safe for a hundred thousand elements") {
        val n = 100_000
        val linked = (0 until n).toList().persistent()
        linked.contains(n - 1) { element, sought -> element == sought } shouldBe true
        linked.contains(n) { element, sought -> element == sought } shouldBe false
        ((n - 1) in linked) shouldBe true
        (n !in linked) shouldBe true
    }

    test("traversals remain stack safe for a hundred thousand elements") {
        val n = 100_000
        val linked = (0 until n).toList().persistent()
        linked.size() shouldBe n
        linked.count { it % 2 == 0 } shouldBe n / 2
        linked.foldLeft(0L) { acc, value -> acc + value } shouldBe n.toLong() * (n - 1) / 2
        linked.reverse().values() shouldBe (0 until n).reversed().toList()
        linked.map { it.toLong() + 1 }.values() shouldBe (1..n).map { it.toLong() }
        linked.filter { it % 2 == 0 }.values() shouldBe (0 until n step 2).toList()
        val rendered = linked.toString()
        rendered.startsWith("0 1 2 ") shouldBe true
        rendered.endsWith("99999 ") shouldBe true
        rendered.count { it == ' ' } shouldBe n
    }
})
