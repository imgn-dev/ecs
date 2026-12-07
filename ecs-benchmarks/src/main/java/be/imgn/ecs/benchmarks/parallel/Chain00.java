package be.imgn.ecs.benchmarks.parallel;

import be.imgn.ecs.Delta;
import be.imgn.ecs.benchmarks.components.Link0;

/// Step 0 of chain 0 of `chains`: it writes `Link0`, as the chain's three other steps do, so the four run in the
/// defined order (host names), and no edge ties the chain to the three others.
final class Chain00 {

    @Chained
    void step(Link0 link, @Delta float delta) {
        link.v(Kernels.heavy(link.v(), Kernels.FACTOR, Kernels.OFFSET, delta));
    }
}
