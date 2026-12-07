package be.imgn.ecs.spi;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;

/// The world's change counter, alone on its cache lines: [SystemPadding] before it, the padding of its final subclass
/// [PaddedCounter] after it. Advanced at every system start, flush and observer batch and at the end of every tick.
///
/// Without workers only the loop thread advances it, with a plain increment; once the engine has workers, a
/// `getAndAdd`. The engine chooses once, when it is built, before any tick.
abstract class ChangeCounter extends SystemPadding {

    private static final VarHandle VALUE;

    static {
        try {
            VALUE = MethodHandles.lookup().findVarHandle(ChangeCounter.class, "value", int.class);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
        // A call through a var handle is linked the first time it runs, which allocates on the thread running it; the
        // atomic advance first runs in a tick, so it is linked here.
        var scratch = new ChangeCounter() {};
        scratch.atomic(true);
        if (scratch.advance() != 1) {
            throw new ExceptionInInitializerError("The counter cannot be advanced");
        }
    }

    private int value;
    private boolean atomic;

    final int get() {
        return value;
    }

    final int advance() {
        if (atomic) {
            return (int) VALUE.getAndAdd(this, 1) + 1;
        }
        return ++value;
    }

    final void seed(int value) {
        this.value = value;
    }

    final void atomic(boolean atomic) {
        this.atomic = atomic;
    }
}
