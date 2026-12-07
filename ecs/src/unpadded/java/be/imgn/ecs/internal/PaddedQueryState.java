package be.imgn.ecs.internal;

/// A query's state: [QueryState] without
/// padding: the unpadded build's version (`-Punpadded`).
final class PaddedQueryState extends QueryState {

    PaddedQueryState(
            WorldImpl world,
            AspectMasks masks,
            boolean parameter,
            int poolDepth,
            int[][] changedGroups,
            int[][] addedGroups) {
        super(world, masks, parameter, poolDepth, changedGroups, addedGroups);
    }
}
