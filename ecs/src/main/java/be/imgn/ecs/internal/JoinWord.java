package be.imgn.ecs.internal;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;

/// The join word of the parallel scheduler and its failed flag, alone on their cache lines: [LeftPadding] before
/// them, the padding of the final subclass [PaddedJoin] after them.
///
/// The word holds the tick's epoch in its high 32 bits, the open bit (bit 31), and the number of workers that joined
/// the tick in its low 31 bits. A worker joins by a compare-and-set that adds one, which succeeds only for the epoch it
/// saw and while the bit is set; it leaves by subtracting one. The loop thread opens a tick by writing a new epoch
/// with the bit set, the release that publishes the tick's reset state, and closes it by clearing the bit once no
/// worker remains, the acquire that makes everything the workers wrote visible.
abstract class JoinWord extends LeftPadding {

    static final long OPEN = 1L << 31;
    static final long JOINED = OPEN - 1;

    private static final VarHandle WORD;
    private static final VarHandle FAILED;

    static {
        try {
            var lookup = MethodHandles.lookup();
            WORD = lookup.findVarHandle(JoinWord.class, "word", long.class);
            FAILED = lookup.findVarHandle(JoinWord.class, "failed", boolean.class);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
        // A call through a var handle is linked the first time it runs, which allocates on the thread running it. Some
        // of these accesses run only on rare paths of a tick, so each one is linked here, when the engine is built.
        var scratch = new JoinWord() {};
        scratch.open(1);
        if (!scratch.join(scratch.word())) {
            throw new ExceptionInInitializerError("The join word cannot be accessed");
        }
        scratch.leave();
        scratch.failed(true);
        if (!scratch.close(scratch.word()) || !scratch.failed()) {
            throw new ExceptionInInitializerError("The join word cannot be accessed");
        }
    }

    private long word;
    private boolean failed;

    static int epoch(long word) {
        return (int) (word >>> Integer.SIZE);
    }

    static boolean isOpen(long word) {
        return (word & OPEN) != 0;
    }

    static int joined(long word) {
        return (int) (word & JOINED);
    }

    final long word() {
        return (long) WORD.getVolatile(this);
    }

    /// Opens a tick of an epoch, with no worker joined; the release that publishes the tick's reset state.
    final void open(int epoch) {
        WORD.setVolatile(this, (long) epoch << Integer.SIZE | OPEN);
    }

    /// Joins the tick of an epoch, if it is still open.
    final boolean join(long seen) {
        return isOpen(seen) && WORD.compareAndSet(this, seen, seen + 1);
    }

    /// Leaves the tick joined; the release that publishes what the worker wrote.
    final void leave() {
        WORD.getAndAdd(this, -1L);
    }

    /// Closes the tick if no worker is in it; the acquire that makes what they wrote visible.
    final boolean close(long seen) {
        return joined(seen) == 0 && WORD.compareAndSet(this, seen, seen & ~OPEN);
    }

    final boolean failed() {
        return (boolean) FAILED.getVolatile(this);
    }

    final void failed(boolean failed) {
        FAILED.setVolatile(this, failed);
    }
}
