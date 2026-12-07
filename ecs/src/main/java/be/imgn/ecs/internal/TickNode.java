package be.imgn.ecs.internal;

/// A node of a graph the [ParallelTick] runs: a system, a `@Parallel` system split into chunks, or a keyless phase
/// entry or exit node, which completes inline as soon as it is ready. Behind this interface the scheduler is tested
/// with simulated nodes.
interface TickNode {

    /// A phase entry or exit node: no work, completed inline by the participant that makes it ready.
    int KEYLESS = 0;

    /// A node run whole by the participant that takes it: [#run(int, float)].
    int PLAIN = 1;

    /// A node split into chunks, a [ChunkedNode]: [ChunkedNode#open(int, float)], then its chunks.
    int CHUNKED = 2;

    /// Returns the node's kind: [#KEYLESS], [#PLAIN] or [#CHUNKED].
    int kind();

    /// Runs a plain node on a participant; an inactive one does nothing.
    ///
    /// @param participant the participant: 0 for the thread that ticks, worker `w` is `w + 1`
    void run(int participant, float delta);

    /// Called once on the thread that completes the node, after its run or its last chunk and before its successors
    /// are released.
    void completed(int participant);
}
