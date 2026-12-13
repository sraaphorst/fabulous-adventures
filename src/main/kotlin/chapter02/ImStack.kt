package org.vorpal.chapter02

/**
 * A persistent last-in, first-out stack, represented by [Empty] or [ImmutableStack].
 *
 * Nodes are immutable and versions share tails. Stored element objects may themselves
 * be mutable. Covariance permits widening the element type; [Nothing] makes the empty
 * singleton usable as a stack of any type, including nullable types.
 *
 * Only the nonempty case exposes the peek and pop properties. Use an exhaustive
 * `when` or a type check to access them; [isNotEmpty] alone does not smart-cast a stack.
 * Iteration visits the top first without changing the stack.
 */
sealed interface ImStack<out T> : Iterable<T> {
    /** Whether this stack is [Empty], in O(1) time and space. */
    val isEmpty: Boolean
    /** The negation of [isEmpty]; this Boolean does not establish a nonempty type. */
    val isNotEmpty: Boolean
        get() = !isEmpty

    /**
     * Returns a stack in reverse iteration order, sharing element objects but not
     * nonempty nodes. Empty returns the same singleton. For n elements, takes O(n)
     * time, O(1) auxiliary traversal space, and allocates n result nodes.
     * Traversal is stack safe. Overrides preserve the receiver's empty/nonempty case
     * in their return types, without requiring casts at the call site.
     */
    fun reverse(): ImStack<T>

    /** The shared empty stack; it has neither a top value nor a tail to pop. */
    object Empty : ImStack<Nothing> {
        override val isEmpty: Boolean = true
        /** Returns this singleton in O(1) time and space, without allocating nodes. */
        override fun reverse(): Empty = Empty
        /** Returns an exhausted iterator; calling next throws [NoSuchElementException]. */
        override fun iterator(): Iterator<Nothing> = emptyList<Nothing>().iterator()
    }

    /**
     * A nonempty stack holding [peek] above the existing [pop] stack.
     * Construction takes O(1) time and allocates one node, without copying the tail.
     * The default tail is [Empty], yielding a singleton stack.
     * Reading either property takes O(1) time and space and does not modify the stack.
     *
     * Generated equality, hashing, and string rendering recurse through tails and may
     * overflow the call stack on deep stacks; their costs also depend on the elements.
     *
     * @property peek The top element, which may be null when T permits it.
     * @property pop The exact shared tail: the stack remaining after removing the top.
     */
    data class ImmutableStack<T>(val peek: T, val pop: ImStack<T> = Empty) : ImStack<T> {
        override val isEmpty: Boolean = false

        /**
         * Returns a statically nonempty reversed stack. Seeds the accumulator with
         * [peek] and folds over [pop], so every element is included exactly once.
         * Takes O(n) time and O(1) auxiliary traversal space, allocating n result nodes.
         */
        override fun reverse(): ImmutableStack<T> =
            pop.fold(ImStack.ImmutableStack(peek)) { acc, value -> acc.push(value) }

        /**
         * Returns an independent lazy iterator, visiting values from top to bottom.
         * A locally mutable cursor leaves all stack versions unchanged. Traversing n
         * nodes takes O(n) time and O(1) auxiliary space, without recursive traversal
         * or copying nodes. Exhausted next calls throw [NoSuchElementException].
         */
        override fun iterator(): Iterator<T> = iterator {
            var current: ImStack<T> = this@ImmutableStack
            while (current is ImmutableStack) {
                yield(current.peek)
                current = current.pop
            }
        }
    }
}

/**
 * Prepends [value], returning a statically nonempty stack whose tail is exactly this
 * stack. Takes O(1) time and auxiliary space and allocates one node.
 *
 * This extension introduces its own type parameter, avoiding an input use of the
 * interface's covariant T. Inference can choose a common supertype of the receiver's
 * elements and [value]. Empty and nonempty receivers use the same construction.
 */
fun <T> ImStack<T>.push(value: T): ImStack.ImmutableStack<T> =
    ImStack.ImmutableStack(value, this)
