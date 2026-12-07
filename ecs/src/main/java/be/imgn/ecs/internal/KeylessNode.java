package be.imgn.ecs.internal;

/// A phase's entry or exit node in a parallel group's graph: no work, completed inline as soon as it is ready. It
/// stays in the graph so that a phase boundary of `n` and `m` systems costs `n + m` edges, not `n × m`.
final class KeylessNode implements TickNode {

    static final KeylessNode INSTANCE = new KeylessNode();

    private KeylessNode() {}

    @Override
    public int kind() {
        return KEYLESS;
    }

    @Override
    public void run(int participant, float delta) {}

    @Override
    public void completed(int participant) {}
}
