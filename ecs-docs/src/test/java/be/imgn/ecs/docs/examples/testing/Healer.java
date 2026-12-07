package be.imgn.ecs.docs.examples.testing;

import be.imgn.ecs.Read;

public class Healer {
    @Battle
    void heal(@Read Health health) {
        throw new AssertionError("left out by the test's host filter");
    }
}
