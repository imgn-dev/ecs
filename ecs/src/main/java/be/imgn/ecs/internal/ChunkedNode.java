package be.imgn.ecs.internal;

/// A node split into chunks: opened by the participant that takes it, which fixes its chunk count for the tick and
/// publishes it in the scheduler's registry by a volatile write of its claim counter; every participant then claims
/// chunks by incrementing that counter, and the one whose chunk brings the finished counter to the chunk count
/// completes the node.
///
/// Both counters are padded cells: they are written by every participant, once per chunk.
abstract class ChunkedNode implements TickNode {

    /// The claim counter of a node not opened in this tick: no claim succeeds.
    static final int CLOSED = Integer.MAX_VALUE;

    private final PaddedInt claim = new PaddedInt(CLOSED);
    private final PaddedInt finished = new PaddedInt(0);
    // Written before the claim counter is published, read after it is read.
    private int chunks;
    // Whether the node completed in this tick; read by the failure path once every participant left.
    private boolean done;

    @Override
    public final int kind() {
        return CHUNKED;
    }

    @Override
    public final void run(int participant, float delta) {
        throw new UnsupportedOperationException("A chunked node runs by chunks");
    }

    final PaddedInt claim() {
        return claim;
    }

    final PaddedInt finished() {
        return finished;
    }

    /// Returns the number of chunks of the tick, 0 until the node opened with some.
    final int chunks() {
        return chunks;
    }

    final void chunks(int chunks) {
        this.chunks = chunks;
    }

    final boolean done() {
        return done;
    }

    final void done(boolean done) {
        this.done = done;
    }

    /// Opens the node on the participant that took it.
    ///
    /// @return its number of chunks; 0 completes the node at once (inactive, not firing, or no row)
    abstract int open(int participant, float delta);

    /// Runs one chunk on a participant.
    abstract void runChunk(int participant, int chunk);

    /// Ends what the node began when a tick failed after it opened and before it completed; on the thread that
    /// ticks, once every participant left.
    abstract void abandon();

    /// Resets the node for a tick; on the thread that ticks, before the tick opens.
    final void reset() {
        claim.plain(CLOSED);
        finished.plain(0);
        chunks = 0;
        done = false;
    }
}
