package be.imgn.ecs.benchmarks.spike;

import be.imgn.ecs.benchmarks.spike.components.Position;

/** The static helpers of {@code $Position$$Component}, in the generated shape (vision §4.1, §4.3). */
final class PositionColumns {
    private PositionColumns() {}

    static void load(Position c, float[] x, float[] y, int row) {
        c.x = x[row];
        c.y = y[row];
    }

    static void store(Position c, float[] x, float[] y, int row) {
        x[row] = c.x;
        y[row] = c.y;
    }

    /** The tracked write-back: writes the fields and tells whether any field's bits changed. */
    static boolean storeChanged(Position c, float[] x, float[] y, int row) {
        var differences = (Float.floatToRawIntBits(c.x) ^ Float.floatToRawIntBits(x[row]))
                | (Float.floatToRawIntBits(c.y) ^ Float.floatToRawIntBits(y[row]));
        x[row] = c.x;
        y[row] = c.y;
        return differences != 0;
    }
}
