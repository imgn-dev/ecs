package be.imgn.ecs.benchmarks.spike;

/** The workloads of the spike (milestone 1, *Spike*). */
public enum Workload {
    /** {@code move(Position, @Read Velocity, @Delta float)}: two small components, every field used. */
    W1,
    /** One field of a sixteen-field {@code @Read} component written into a one-field component. */
    W2,
    /** W1 over two equal tables, {@code Position} tracked (stamped on change) in one of them. */
    W3,
    /** W1 with the host method never inlined: a large system. */
    W4
}
