package org.vorpal.chapter02

/**
 * A mutable FIFO queue with undo and redo of successful enqueue/dequeue operations.
 *
 * Starts empty with no history. Each successful mutation records an immutable queue
 * version in [UndoRedo]; a new mutation discards any redo branch. Reads, iteration,
 * and failed operations do not record history. Undo and redo restore whole queue
 * versions without copying their elements or recomputing stack transfers.
 *
 * Immutable versions share structure, but element objects are also shared: changing
 * an element externally is not reversed by undo. History retains old queue versions
 * and their reachable elements until discarded or this wrapper becomes unreachable.
 * The wrapper is invariant in T and is not thread-safe.
 *
 * Enqueue, peek, availability queries, undo, and redo take O(1) time. Dequeue may take
 * O(n) time and allocate O(n) stack nodes for a transfer, with O(1) auxiliary traversal
 * space. Dequeues are amortized O(1) along an uninterrupted forward queue history;
 * undo followed by a new dequeue may repeat a transfer from the restored version.
 */
class UndoRedoQueue<T> : Iterable<T> {
    private val _queue: UndoRedo<ImQueue<T>> = UndoRedo(ImQueue.Empty)

    /**
     * Appends [item], records the old queue for undo, and clears redo history.
     * Takes O(1) time and allocation. Null is a normal element when T permits it.
     */
    fun enqueue(item: T) {
        val next = when (val queue = _queue.state) {
            ImQueue.Empty -> ImQueue.Empty.enqueue(item)
            is ImQueue.ImmutableQueue -> queue.enqueue(item)
        }
        _queue.doAction(next)
    }

    /**
     * Returns the oldest element in O(1) time without changing contents or history.
     *
     * @throws NoSuchElementException if empty; undo/redo availability is unchanged.
     */
    fun peek(): T = when (val queue = _queue.state) {
        ImQueue.Empty -> throw NoSuchElementException()
        is ImQueue.ImmutableQueue -> queue.peek
    }

    /**
     * Removes and returns the oldest element, records the old queue for undo, and
     * clears redo history. May reverse the enqueue stack; see the class complexity notes.
     *
     * @throws NoSuchElementException if empty; contents and history remain unchanged.
     */
    fun dequeue(): T = when (val queue = _queue.state) {
        ImQueue.Empty -> throw NoSuchElementException()
        is ImQueue.ImmutableQueue -> {
            val next = queue.peek
            _queue.doAction(queue.dequeue)
            return next
        }
    }

    /** Whether the current queue is empty; computed on each read without changing history. */
    val isEmpty: Boolean
        get() = _queue.state.isEmpty
    /** Whether a previous queue version is available, even if the current queue is empty. */
    val canUndo: Boolean
        get() = _queue.canUndo
    /** Whether an undone queue version is available; computed without changing history. */
    val canRedo: Boolean
        get() = _queue.canRedo

    /**
     * Restores the preceding queue version in O(1) time, making the old current version
     * available for redo. Returns Unit rather than a queue element.
     *
     * @throws NoSuchElementException if no undo is available; contents and history
     * remain unchanged.
     */
    fun undo() { _queue.undo() }
    /**
     * Restores the next undone queue version in O(1) time, making the old current
     * version available for undo. Returns Unit rather than a queue element.
     *
     * @throws NoSuchElementException if no redo is available; contents and history
     * remain unchanged.
     */
    fun redo() { _queue.redo() }

    /**
     * Returns an independent FIFO iterator over the version current at this call.
     * Later mutations, undo, and redo leave it unchanged, even before its first read.
     * Creating or consuming it does not record history. Creation is O(1); full traversal
     * is O(n), with temporary stack nodes for pending enqueued elements. Traversal is
     * stack safe. Exhausted next calls throw [NoSuchElementException].
     */
    override fun iterator(): Iterator<T> = _queue.state.iterator()
}
