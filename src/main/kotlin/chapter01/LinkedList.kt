package org.vorpal.chapter01

/**
 * A persistent singly linked list: the inductive type `List<T> ≅ 1 + T × List<T>`.
 *
 * [Empty] is the base case and [Cons] stores a head and another list. Nodes are
 * immutable, so versions can share tails; element objects themselves may be mutable.
 * Covariance allows a list of a subtype to be used as a list of its supertype.
 * `Nothing`, Kotlin's bottom type, lets the empty singleton inhabit every list type.
 *
 * Traversals use a tail-recursive fold and constant traversal stack space. Generated
 * [Cons.equals] and [Cons.hashCode] recurse through tails and are not stack safe for
 * very deep lists; their costs also depend on element equality and hashing.
 */
sealed class LinkedList<out T> {
    /** The shared empty list, with no element or tail. */
    data object Empty : LinkedList<Nothing>()
    /** A nonempty node holding [value] and sharing the existing [tail]; O(1) construction. */
    data class Cons<T>(val value: T, val tail: LinkedList<T>): LinkedList<T>()

    /** Whether this is [Empty], in O(1) time and auxiliary space. */
    val isEmpty: Boolean
        get() = this is Empty

    /** Whether this is a [Cons], in O(1) time and auxiliary space. */
    val isNotEmpty: Boolean
        get() = !isEmpty

    /** Counts nodes in O(n) time and O(1) auxiliary space; the result uses [Int]. */
    fun size(): Int =
        foldLeft(0) { sz, _ -> sz + 1 }

    /**
     * Retains matching values in original order, calling [predicate] once per value
     * from left to right. For n values and k matches, traversal takes O(n) time plus
     * predicate costs, with O(1) auxiliary traversal space. The intermediate reversed
     * list and the result each allocate k nodes (O(k) total allocation).
     */
    fun filter(predicate: (T) -> Boolean): LinkedList<T> =
        foldLeft<T, LinkedList<T>>(Empty) { acc, value ->
            if (predicate(value)) acc.push(value) else acc
        }.reverse()

    /**
     * Transforms each value once, left to right, preserving order. O(n) traversal time
     * plus [f]'s costs and O(1) auxiliary traversal space; allocates n intermediate
     * nodes and n result nodes, in addition to values allocated by [f].
     */
    fun <R> map(f: (T) -> R): LinkedList<R> =
        foldLeft<T, LinkedList<R>>(Empty) { acc, value ->
            acc.push(f(value))
        }.reverse()

    /**
     * Folds left by prepending to an initially empty accumulator. O(n) time,
     * O(1) auxiliary space and n fresh result nodes; element objects are shared.
     * The traversal is stack safe, including for the empty list.
     */
    fun reverse(): LinkedList<T> =
        foldLeft<T, LinkedList<T>>(Empty) { acc, value ->
            acc.push(value)
        }

    /**
     * Counts matches, evaluating [predicate] once per value in traversal order.
     * O(n) traversal time plus predicate costs and O(1) auxiliary traversal space.
     */
    fun count(predicate: (T) -> Boolean): Int =
        foldLeft(0) { sz, value ->
            if (predicate(value)) sz + 1 else sz
        }

    /**
     * Renders values head first, with one space after every value, including the last.
     * Empty renders as `""`; null elements render as `"null "`. Local builder mutation
     * does not mutate the list. Traversal is stack safe, with O(n + L) work plus
     * element-rendering costs and O(L) builder space and result storage for L output
     * characters. Element rendering itself need not be stack safe.
     */
    final override fun toString(): String =
        foldLeft(StringBuilder()) { builder, value ->
            builder.append(value).append(' ')
        }.toString()
}

/**
 * Prepends [value] in O(1) time and auxiliary space, allocating one result node whose
 * tail is exactly this list. Existing versions remain available without copying.
 *
 * An extension introduces its own type parameter: a member consuming the class's
 * covariant T would use it in a forbidden input position. Here T may be inferred as
 * a common supertype of the receiver's elements and the new value.
 */
fun <T> LinkedList<T>.push(value: T): LinkedList<T> =
    LinkedList.Cons(value, this)

/**
 * Accumulates from head to tail, beginning with [initial]. Returns [initial] unchanged
 * for [LinkedList.Empty]; otherwise calls [f] exactly once per node, passing the
 * previous accumulator and current value. Equivalent to `f(f(initial, x1), x2)`
 * for two elements; [f] need not be associative.
 *
 * The tail-recursive helper compiles to a loop: O(n) traversal work and O(1)
 * auxiliary traversal space. Total time, accumulator allocation, and stack safety
 * of callback execution additionally depend on [f].
 */
fun <T, R> LinkedList<T>.foldLeft(initial: R, f: (R, T) -> R): R {
    tailrec
    fun aux(curr: LinkedList<T>, acc: R): R = when (curr) {
        is LinkedList.Empty -> acc
        is LinkedList.Cons -> aux(curr.tail, f(acc, curr.value))
    }
    return aux(this, initial)
}

/**
 * Searches from head to tail, comparing each element with [value] using [equals].
 * The callback receives the current element first and the sought value second.
 * Returns false for an empty list without invoking the callback, and stops at the
 * first match. The callback need not be symmetric; its argument order is significant.
 *
 * Examines at most n nodes in O(n) traversal time plus comparison costs, using O(1)
 * auxiliary traversal space and allocating no list nodes. Tail recursion makes the
 * traversal stack safe; callback stack use and allocations depend on [equals].
 */
tailrec
fun <T> LinkedList<T>.contains(
    value: T,
    equals: (T, T) -> Boolean
): Boolean = when (this) {
    is LinkedList.Empty -> false
    is LinkedList.Cons if equals(this.value, value) -> true
    is LinkedList.Cons -> this.tail.contains(value, equals)
}

/**
 * Tests membership using Kotlin's null-safe structural equality (`==`).
 * Supports `value in list` and `value !in list`; no ordering or [Comparable] is required.
 *
 * The membership contract is the same as the comparison overload with `==`:
 * stop at the first match, with O(n) worst-case comparisons and O(1) auxiliary
 * traversal space. Element equality costs are additional.
 */
operator fun <T> LinkedList<T>.contains(value: T): Boolean =
    this.contains(value) { a, b -> a == b }
