package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Link3;

/// Step 0 of chain 3 of `chains`: it writes `Link3`, as the chain's three other steps do, so the four run in the
/// defined order (host names), and no edge ties the chain to the three others.
final class Chain30 {

    @Chained
    void step(Link3 link, @Delta float delta) {
        link.v(Kernels.heavy(link.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }
}
