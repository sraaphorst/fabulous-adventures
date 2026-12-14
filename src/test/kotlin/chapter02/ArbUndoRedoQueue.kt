package org.vorpal.chapter02

import io.kotest.property.Arb
import io.kotest.property.arbitrary.bind
import io.kotest.property.arbitrary.int
import io.kotest.property.arbitrary.list
import io.kotest.property.arbitrary.map

/** Test commands retained separately so properties can replay them against an independent model. */
internal sealed interface UndoRedoQueueAction<out T> {
    data class Enqueue<T>(val value: T) : UndoRedoQueueAction<T>
    data object Dequeue : UndoRedoQueueAction<Nothing>
    data object Undo : UndoRedoQueueAction<Nothing>
    data object Redo : UndoRedoQueueAction<Nothing>
    data object Peek : UndoRedoQueueAction<Nothing>
}

internal fun <T> Arb.Companion.undoRedoQueueActions(
    elementArb: Arb<T>,
    operations: IntRange,
): Arb<List<UndoRedoQueueAction<T>>> {
    val action: Arb<UndoRedoQueueAction<T>> = Arb.bind(Arb.int(0..4), elementArb) { kind, value ->
        when (kind) {
            0 -> UndoRedoQueueAction.Enqueue(value)
            1 -> UndoRedoQueueAction.Dequeue
            2 -> UndoRedoQueueAction.Undo
            3 -> UndoRedoQueueAction.Redo
            else -> UndoRedoQueueAction.Peek
        }
    }
    return Arb.list(action, operations)
}

/**
 * Generates fresh mutable queues by replaying generated command histories from empty.
 * [operations] bounds the inclusive number of attempted commands, not the queue size
 * or retained history depth. The default allows empty and nonempty histories.
 *
 * Commands include enqueue, dequeue, undo, redo, and peek. Unavailable operations are
 * skipped. Values come from [elementArb], including null when supported. Mapping the
 * command-list arbitrary retains shrinking support and reconstructs a fresh wrapper
 * for each mapped history, including shrink candidates. Histories may contain both
 * undo and redo entries; this generator does not merely populate current contents.
 */
fun <T> Arb.Companion.undoRedoQueue(
    elementArb: Arb<T>,
    operations: IntRange = 0..100,
): Arb<UndoRedoQueue<T>> =
    Arb.undoRedoQueueActions(elementArb, operations).map { actions ->
        UndoRedoQueue<T>().apply {
            for (action in actions) {
                when (action) {
                    is UndoRedoQueueAction.Enqueue -> enqueue(action.value)
                    UndoRedoQueueAction.Dequeue -> if (!isEmpty) dequeue()
                    UndoRedoQueueAction.Undo -> if (canUndo) undo()
                    UndoRedoQueueAction.Redo -> if (canRedo) redo()
                    UndoRedoQueueAction.Peek -> if (!isEmpty) peek()
                }
            }
        }
    }
