package be.imgn.ecs.benchmarks.spike;

/** The world's change counter, advanced when a system starts. */
final class StampCounter {
    private int value;

    int advance() {
        return ++value;
    }
}
