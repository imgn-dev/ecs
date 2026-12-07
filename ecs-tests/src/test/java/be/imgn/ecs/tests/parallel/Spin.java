package be.imgn.ecs.tests.parallel;

/// Busy-waits, so a system lasts long enough for another participant to take the next node.
final class Spin {

    private Spin() {}

    /// Busy-waits for a duration.
    ///
    /// @param nanos the duration
    static void nanos(long nanos) {
        var end = System.nanoTime() + nanos;
        while (System.nanoTime() < end) {
            Thread.onSpinWait();
        }
    }
}
