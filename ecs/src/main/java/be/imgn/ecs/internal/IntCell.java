package be.imgn.ecs.internal;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;

/// An int written by several threads, alone on its cache lines: [LeftPadding] before it, the padding of its final
/// subclass [PaddedInt] after it. Plain, volatile and atomic access go through a [VarHandle], so each use picks
/// the ordering it needs.
abstract class IntCell extends LeftPadding {

    private static final VarHandle VALUE;

    static {
        try {
            VALUE = MethodHandles.lookup().findVarHandle(IntCell.class, "value", int.class);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private int value;

    IntCell(int value) {
        this.value = value;
    }

    final int plain() {
        return value;
    }

    final void plain(int value) {
        this.value = value;
    }

    final int get() {
        return (int) VALUE.getVolatile(this);
    }

    final void set(int value) {
        VALUE.setVolatile(this, value);
    }

    final int getAndIncrement() {
        return (int) VALUE.getAndAdd(this, 1);
    }

    final int incrementAndGet() {
        return (int) VALUE.getAndAdd(this, 1) + 1;
    }

    final int decrementAndGet() {
        return (int) VALUE.getAndAdd(this, -1) - 1;
    }

    final boolean compareAndSet(int expected, int value) {
        return VALUE.compareAndSet(this, expected, value);
    }
}
