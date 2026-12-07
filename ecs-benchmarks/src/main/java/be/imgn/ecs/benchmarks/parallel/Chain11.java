package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Link1;

/// Step 1 of chain 1 of `chains`: it writes `Link1`, as the chain's three other steps do, so the four run in the
/// defined order (host names), and no edge ties the chain to the three others.
final class Chain11 {

    @Chained
    void step(Link1 link, @Delta float delta) {
        link.v(Kernels.heavy(link.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }
}
