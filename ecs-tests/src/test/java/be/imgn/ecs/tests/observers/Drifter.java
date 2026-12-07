package be.imgn.ecs.tests.observers;

import be.imgn.ecs.tests.components.Locus;
import be.imgn.inject.Inject;

/// A system the chill observer deactivates: it moves every placed entity one unit to the right.
public final class Drifter {

    /// Creates the host.
    @Inject
    public Drifter() {}

    @Vigil
    void drift(Locus locus) {
        locus.x(locus.x() + 1);
    }
}
