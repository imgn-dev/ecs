package be.imgn.ecs.docs.examples.testing;

import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// Counts the hosts of this package that were created, one injector at a time.
@Singleton
public final class Constructions {
    private int healers;

    /// Creates a count of zero.
    @Inject
    public Constructions() {}

    void healer() {
        healers++;
    }

    int healers() {
        return healers;
    }
}
