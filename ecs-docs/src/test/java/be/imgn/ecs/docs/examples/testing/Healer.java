package be.imgn.ecs.docs.examples.testing;

import be.imgn.ecs.Read;
import be.imgn.inject.Inject;

public class Healer {
    @Inject
    public Healer(Constructions constructions) {
        constructions.healer();
    }

    @Battle
    void heal(@Read Health health) {
        throw new AssertionError("left out by the test's host filter");
    }
}
