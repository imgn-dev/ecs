package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;
import be.imgn.ecs.Relation;

/// A relationship whose sources lose it when their target is destroyed, `RelationshipBenchmark`'s `REMOVE` case.
@Component
@Relation
public class Bound {
    /// The target.
    @EntityRef
    public long target;
}
