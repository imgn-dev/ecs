package be.imgn.ecs.internal;

/// What a participant of the parallel scheduler runs next, a node or a chunk, written by that participant on every
/// hand-off, alone on its cache lines: [LeftPadding] before it, the padding of its final subclass [PaddedStep] after
/// it.
abstract class StepCell extends LeftPadding {

    private int node;
    // The chunked node's index in the registry for a chunk, -1 for a node.
    private int registry = -1;
    private int chunk;

    final int node() {
        return node;
    }

    /// Sets a node to run.
    final void node(int node) {
        this.node = node;
        registry = -1;
    }

    final int registry() {
        return registry;
    }

    final int chunk() {
        return chunk;
    }

    /// Sets a chunk to run: the chunked node's index in the registry and the chunk.
    final void chunk(int registry, int chunk) {
        this.registry = registry;
        this.chunk = chunk;
    }
}
