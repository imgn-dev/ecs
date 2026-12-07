package be.imgn.ecs.tests.modules;

import be.imgn.ecs.Read;
import be.imgn.ecs.Standalone;
import be.imgn.ecs.Writes;
import be.imgn.ecs.tests.modules.components.Glow;
import be.imgn.inject.Inject;

/// A `Drawing` system, a system of its phase and a standalone system: a group filter drops the first two and keeps
/// the third.
public final class Painter {

    private final Counts counts;

    /// Creates the host, counting the construction.
    ///
    /// @param counts the injector's counts
    @Inject
    public Painter(Counts counts) {
        this.counts = counts;
        counts.add("painter");
    }

    @PreDrawing
    @Writes(Counts.class)
    void prime() {
        counts.add("primed");
    }

    @Drawing
    @Writes(Counts.class)
    void paint(@Read Glow glow) {
        counts.add("painted");
    }

    @Standalone
    void overlay() {
        counts.add("overlaid");
    }
}
