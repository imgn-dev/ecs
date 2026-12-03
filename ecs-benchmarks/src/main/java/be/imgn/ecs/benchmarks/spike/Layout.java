package be.imgn.ecs.benchmarks.spike;

/// Column indices of the spike's tables: one column per field, components in a fixed order.
final class Layout {
    /// W1, W3, W4: `Position.x`, `Position.y`, `Velocity.dx`, `Velocity.dy`.
    static final int X = 0;

    static final int Y = 1;
    static final int DX = 2;
    static final int DY = 3;
    static final int MOVE_COLUMNS = 4;

    /// W2: `One.value`, then `Wide.f0` to `Wide.f15`.
    static final int VALUE = 0;

    static final int WIDE = 1;
    static final int WIDE_FIELDS = 16;
    static final int COPY_COLUMNS = WIDE + WIDE_FIELDS;

    /// The field of `Wide` that W2 reads.
    static final int READ_FIELD = 3;

    private Layout() {}
}
