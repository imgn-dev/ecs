package be.imgn.ecs.docs.examples.structuralchanges;

import be.imgn.ecs.After;
import be.imgn.ecs.Read;
import be.imgn.ecs.With;

public class Salvage {
    private int found;

    @Combat
    @After(Wrecks.class)
    @With(Wreck.class)
    void collect(@Read Position position) {
        found++;
    }

    int found() {
        return found;
    }
}
