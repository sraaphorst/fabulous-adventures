package org.vorpal.chapter02

/**
 * A mutable FIFO wrapper around a persistent [ImQueue].
 *
 * Mutations replace the backing queue reference; they do not modify existing queue
 * versions. [asImmutable] and [iterator] expose snapshots that survive later wrapper
 * changes. Sharing is structural: mutable element objects remain shared.
 *
 * This wrapper is invariant in T because it both accepts and returns elements.
 * It is not thread-safe; immutable snapshots do not synchronize wrapper operations.
 * Enqueue is O(1), peek and snapshot creation are O(1), and dequeue is amortized O(1)
 * along a linear mutation history, with occasional O(n) stack transfers.
 *
 * @constructor Creates a wrapper sharing an initial immutable queue, empty by default.
 * The constructor is internal; callers outside the module can use [ImQueue.asMutable].
 * @property _queue The current immutable version, replaced by successful mutations.
 */
class MutQueue<T> internal constructor(
    private var _queue: ImQueue<T> = ImQueue.Empty
) : Iterable<T> {

    /**
     * Appends [value] in FIFO order in O(1) time and auxiliary space, allocating a
     * queue version and a stack node. Existing snapshots and iterators are unchanged.
     */
    fun enqueue(value: T) {
        _queue = when (val queue = _queue) {
            ImQueue.Empty -> ImQueue.Empty.enqueue(value)
            is ImQueue.ImmutableQueue -> queue.enqueue(value)
        }
    }

    /**
     * Removes and returns the oldest element, including null when T permits it.
     * Usually O(1); transferring k pending elements takes O(k) time and allocates k
     * stack nodes, with O(1) auxiliary traversal space and stack-safe traversal.
     *
     * @throws NoSuchElementException if empty; the backing queue remains unchanged.
     */
    fun dequeue(): T = when(val queue = _queue) {
        is ImQueue.Empty -> throw NoSuchElementException()
        is ImQueue.ImmutableQueue<T> -> {
            val item = queue.peek
            _queue = queue.dequeue
            return item
        }
    }

    /**
     * Returns the oldest element in O(1) time and space, without changing the queue.
     *
     * @throws NoSuchElementException if empty; the backing queue remains unchanged.
     */
    fun peek(): T = when(val queue = _queue) {
        is ImQueue.Empty -> throw NoSuchElementException()
        is ImQueue.ImmutableQueue<T> -> queue.peek
    }

    /**
     * Returns an iterator over the immutable version current at this call, in FIFO
     * order. Later enqueue/dequeue operations do not affect it, even before its first
     * next call. Creation takes O(1); traversal inherits [ImQueue.ImmutableQueue.iterator]
     * costs, including temporary allocation when reversing the enqueue stack.
     * Exhausted next calls throw [NoSuchElementException].
     */
    override fun iterator(): Iterator<T> = _queue.iterator()

    /**
     * Returns the exact current backing queue as an immutable snapshot in O(1) time
     * and space, without copying nodes. Repeated calls before mutation return the
     * same object; subsequent wrapper mutations leave the snapshot unchanged.
     * Element objects are shared, so this is not a deep copy.
     */
    fun asImmutable(): ImQueue<T> = _queue
}
