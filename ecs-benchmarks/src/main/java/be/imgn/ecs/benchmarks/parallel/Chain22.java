package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Link2;

/// Step 2 of chain 2 of `chains`: it writes `Link2`, as the chain's three other steps do, so the four run in the
/// defined order (host names), and no edge ties the chain to the three others.
final class Chain22 {

    @Chained
    void step(Link2 link, @Delta float delta) {
        link.v(Kernels.heavy(link.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }
}
