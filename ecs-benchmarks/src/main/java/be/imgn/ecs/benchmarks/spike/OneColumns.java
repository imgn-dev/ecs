package be.imgn.ecs.benchmarks.spike;

import be.imgn.ecs.benchmarks.spike.components.One;

/** The static helpers of {@code $One$$Component}, in the generated shape (vision §4.1, §4.3). */
final class OneColumns {
    private OneColumns() {}

    static void load(One c, float[] value, int row) {
        c.value = value[row];
    }

    static void store(One c, float[] value, int row) {
        value[row] = c.value;
    }

    /** The tracked write-back: writes the field and tells whether its bits changed. */
    static boolean storeChanged(One c, float[] value, int row) {
        var changed = Float.floatToRawIntBits(c.value) != Float.floatToRawIntBits(value[row]);
        value[row] = c.value;
        return changed;
    }
}
