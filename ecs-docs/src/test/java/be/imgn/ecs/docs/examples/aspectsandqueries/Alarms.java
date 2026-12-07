package be.imgn.ecs.docs.examples.aspectsandqueries;

import be.imgn.ecs.Read;

public class Alarms {
    private int raised;

    @Climate
    @ActiveFoe
    void raise(@Read Position position) {
        raised++;
    }

    int raised() {
        return raised;
    }
}
