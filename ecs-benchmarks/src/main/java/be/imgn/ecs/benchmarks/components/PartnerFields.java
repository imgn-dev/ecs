package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;
import be.imgn.ecs.EntityRef;

/// A link to a companion entity, which `ObserverBenchmark`'s cascade destroys with its owner, in the field shape.
@Component
public class PartnerFields {
    /// The companion's handle.
    @EntityRef
    public long other;
}
