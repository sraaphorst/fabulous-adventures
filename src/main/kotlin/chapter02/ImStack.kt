package org.vorpal.chapter02

/**
 * A persistent last-in, first-out stack, represented by [Empty] or [ImmutableStack].
 *
 * Nodes are immutable and versions share tails. Stored element objects may themselves
 * be mutable. Covariance permits widening the element type; [Nothing] makes the empty
 * singleton usable as a stack of any type, including nullable types.
 *
 * Only the nonempty case exposes peek and pop. Use an exhaustive `when` or a type
 * check to access those operations; [isNotEmpty] alone does not smart-cast a stack.
 * Iteration visits the top first without changing the stack.
 */
sealed interface ImStack<out T> : Iterable<T> {
    /** Whether this stack is [Empty], in O(1) time and space. */
    val isEmpty: Boolean
    /** The negation of [isEmpty]; this Boolean does not establish a nonempty type. */
    val isNotEmpty: Boolean
        get() = !isEmpty

    /** The shared empty stack; it has neither a top value nor a tail to pop. */
    object Empty : ImStack<Nothing> {
        override val isEmpty: Boolean = true
        /** Returns an exhausted iterator; calling next throws [NoSuchElementException]. */
        override fun iterator(): Iterator<Nothing> = emptyList<Nothing>().iterator()
    }

    /**
     * A nonempty stack holding [value] above the existing [next] stack.
     * Construction takes O(1) time and allocates one node, without copying the tail.
     * The default tail is [Empty], yielding a singleton stack.
     *
     * Generated equality, hashing, and string rendering recurse through tails and may
     * overflow the call stack on deep stacks; their costs also depend on the elements.
     */
    data class ImmutableStack<T>(val value: T, val next: ImStack<T> = Empty) : ImStack<T> {
        /** Returns the exact shared tail in O(1) time and space, without modifying this stack. */
        fun pop(): ImStack<T> = next
        /** Returns the top value in O(1) time and space, without removing it. */
        fun peek(): T = value
        override val isEmpty: Boolean = false
        /**
         * Returns an independent lazy iterator, visiting values from top to bottom.
         * A locally mutable cursor leaves all stack versions unchanged. Traversing n
         * nodes takes O(n) time and O(1) auxiliary space, without recursive traversal
         * or copying nodes. Exhausted next calls throw [NoSuchElementException].
         */
        override fun iterator(): Iterator<T> = iterator {
            var current: ImStack<T> = this@ImmutableStack
            while (current is ImmutableStack) {
                yield(current.value)
                current = current.next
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
