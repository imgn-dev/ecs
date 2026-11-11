package be.imgn.ecs.benchmarks.spike;

/** One system of one shape: a tick runs it once, through one virtual call, as the engine does. */
abstract class SpikeSystem {
    /** Runs the system over its tables. */
    abstract void run(float delta);
}
