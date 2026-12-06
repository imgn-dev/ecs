package be.imgn.ecs.benchmarks.query;

/// What `QueryBenchmark`'s systems and baselines compute per read pair: whether two positions are near.
final class Geometry {

    /// The square of the distance under which two positions are near.
    static final float RADIUS_SQUARED = 2.5f;

    private Geometry() {}

    /// Tells whether two positions are near.
    static boolean near(float x, float y, float otherX, float otherY) {
        var dx = otherX - x;
        var dy = otherY - y;
        return dx * dx + dy * dy < RADIUS_SQUARED;
    }
}
