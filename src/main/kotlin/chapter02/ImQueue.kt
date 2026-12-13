package org.vorpal.chapter02

/**
 * A persistent first-in, first-out queue using two immutable stacks.
 *
 * Queue order is the dequeue stack's top-to-bottom order followed by the reverse
 * of the enqueue stack's order. Every [ImmutableQueue] has a nonempty dequeue stack;
 * [Empty] represents the empty queue. Old versions remain usable and share nodes.
 * Stored element objects may themselves be mutable.
 *
 * Covariance permits widening element types, and [Nothing] lets [Empty] serve as a
 * queue of any element type. The sealed hierarchy permits exhaustive matching over
 * [Empty] and [ImmutableQueue]. Each case exposes its own enqueue extension, rather
 * than an enqueue operation on general ImQueue. Emptiness Booleans do not smart-cast
 * to the nonempty case.
 */
sealed interface ImQueue<out T> : Iterable<T> {
    /** Whether this queue is empty; O(1) for the built-in implementations. */
    val isEmpty: Boolean
    /** The negation of [isEmpty]; does not establish a nonempty type. */
    val isNotEmpty: Boolean
        get() = !isEmpty

    /** The shared empty queue, with no peek or dequeue property. */
    object Empty : ImQueue<Nothing> {
        override val isEmpty: Boolean = true
        /** Returns an exhausted iterator; next throws [NoSuchElementException]. */
        override fun iterator(): Iterator<Nothing> = emptyList<Nothing>().iterator()
    }

    /**
     * A nonempty queue with older values in [dequeues] and newer values in [enqueues].
     * Construction takes O(1) time and allocates no stack nodes. The type of [dequeues]
     * enforces nonemptiness; the two stacks together determine FIFO contents.
     *
     * Generated equality and hashing compare representation, not just FIFO contents:
     * different splits between stacks may represent the same sequence but be unequal.
     * Equality, hashing, and string rendering inherit recursive stack traversal and
     * may overflow on deep queues; element operations contribute additional costs.
     *
     * @property enqueues Newer elements, with the newest at the top.
     * @property dequeues Older elements, with the next element to remove at the top.
     */
    data class ImmutableQueue<T>(
        internal val enqueues: ImStack<T>,
        internal val dequeues: ImStack.ImmutableStack<T>
    ): ImQueue<T> {
        override val isEmpty: Boolean = false

        /** The oldest element, read in O(1) time and space without changing the queue. */
        val peek: T = dequeues.peek

        /**
         * Returns the queue without its oldest element, preserving this version.
         * If older elements remain, shares the enqueue stack and remaining dequeue
         * tail. Otherwise reverses a nonempty enqueue stack into the new dequeue stack,
         * or returns [Empty] when both parts are exhausted.
         *
         * Usually O(1) time and allocation; transferring k elements takes O(k) time,
         * allocates k stack nodes, and uses O(1) auxiliary traversal space. Operations
         * have amortized O(1) cost along a linear history. Branching from or repeatedly
         * reading a version can repeat a transfer: this getter does not memoize it.
         */
        val dequeue: ImQueue<T>
            get() = when (val remaining = dequeues.pop) {
                is ImStack.Empty if enqueues is ImStack.ImmutableStack<T> ->
                    ImmutableQueue(ImStack.Empty, enqueues.reverse())
                is ImStack.ImmutableStack<T> -> ImmutableQueue(enqueues, remaining)
                else -> Empty
            }

        /**
         * Returns an independent lazy iterator in FIFO order. Visits [dequeues] first,
         * then reverses [enqueues] when that part is reached. Full traversal is O(n)
         * time with O(k) temporary nodes for k enqueued elements and O(1) other traversal
         * space. It is stack safe and leaves the queue unchanged. Exhausted next calls
         * throw [NoSuchElementException]. Iterators do not cache reversals across calls.
         */
        override fun iterator(): Iterator<T> = iterator {
            yieldAll(dequeues.iterator())
            yieldAll(enqueues.reverse().iterator())
        }
    }
}

/**
 * Creates a statically nonempty singleton queue in O(1) time and space, allocating
 * one stack node and one queue object. The empty singleton remains unchanged.
 */
fun <T> ImQueue.Empty.enqueue(value: T): ImQueue.ImmutableQueue<T> =
    ImQueue.ImmutableQueue(ImStack.Empty, ImStack.ImmutableStack(value))

/**
 * Appends [value] in FIFO order by pushing onto the enqueue stack and sharing the
 * dequeue stack.
 * Takes O(1) time and auxiliary space, allocating one stack node and one queue object.
 * The concrete receiver is invariant in T, so this overload does not widen an
 * existing queue's element type. Choose a broader type when constructing the queue
 * if it must accept different subtypes.
 */
fun <T> ImQueue.ImmutableQueue<T>.enqueue(value: T): ImQueue.ImmutableQueue<T> =
    ImQueue.ImmutableQueue(enqueues.push(value), dequeues)

/**
 * Creates a fresh mutable wrapper sharing this immutable queue in O(1) time and
 * auxiliary space, allocating only the wrapper. Each call returns an independent
 * wrapper: changing it leaves this queue and other wrappers unchanged. Its initial
 * [MutQueue.asImmutable] snapshot is this exact object. Element objects remain shared.
 */
fun <T> ImQueue<T>.asMutable(): MutQueue<T> =
    MutQueue(this)