package org.vorpal.chapter02

/**
 * Mutable undo/redo history for a current state of type [T], backed by persistent stacks.
 *
 * [doAction] records the previous state and discards the redo branch. [undo] and [redo]
 * move the current state onto the opposite history stack before restoring a saved
 * state. Equal successive states are separate history entries; equality is not tested.
 *
 * States are stored by reference, without copying. Use immutable states or ensure
 * stored objects are not subsequently mutated if history must preserve past contents.
 * This helper does not execute commands or reverse external side effects, and it is
 * not thread-safe.
 *
 * Each operation takes O(1) time and auxiliary space, with one stack node allocated
 * per successful action, undo, or redo. Retained history uses O(h) stack nodes for h
 * retained transitions, plus referenced state objects. Discarded nodes can be reclaimed
 * by the runtime; reclamation costs are not included in the operation bounds.
 *
 * @param initial The current state before any action; both histories start empty.
 */
class UndoRedo<T>(initial: T) {
    /** The current state; callers may read it but only this helper can replace it. */
    var state: T = initial
        private set

    // Most recently superseded state first; the current state is stored separately.
    private var _undo: ImStack<T> = ImStack.Empty
    // Next state to restore first; a new action discards this abandoned future.
    private var _redo: ImStack<T> = ImStack.Empty

    /**
     * Records [state] for undo, replaces it with [newState], and clears redo history.
     * Records a transition even when [newState] equals the current state or is the
     * same object. Null is a normal state when T permits it.
     */
    fun doAction(newState: T) {
        _undo = _undo.push(state)
        state = newState
        _redo = ImStack.Empty
    }

    /** Whether an earlier state is available; reading this does not change history. */
    val canUndo: Boolean
        get() = !_undo.isEmpty

    /**
     * Restores and returns the most recent earlier state, saving the old current state
     * for redo. The returned value is the exact stored reference, not a copy.
     *
     * @throws NoSuchElementException if no earlier state exists. State and both
     * histories remain unchanged on this failure.
     */
    fun undo(): T = when(val undo = _undo) {
        is ImStack.Empty -> throw NoSuchElementException("Cannot undo")
        is ImStack.ImmutableStack<T> -> {
            _redo = _redo.push(state)
            state = undo.peek
            _undo = undo.pop
            state
        }
    }

    /** Whether an undone state is available; reading this does not change history. */
    val canRedo: Boolean
        get() = !_redo.isEmpty

    /**
     * Restores and returns the next undone state, saving the old current state for
     * undo. The returned value is the exact stored reference, not a copy.
     *
     * @throws NoSuchElementException if no undone state exists. State and both
     * histories remain unchanged on this failure.
     */
    fun redo(): T = when(val redo = _redo) {
        is ImStack.Empty -> throw NoSuchElementException("Cannot redo")
        is ImStack.ImmutableStack<T> -> {
            _undo = _undo.push(state)
            state = redo.peek
            _redo = redo.pop
            state
        }
    }
}
