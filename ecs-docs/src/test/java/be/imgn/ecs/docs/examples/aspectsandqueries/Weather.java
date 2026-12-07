package be.imgn.ecs.docs.examples.aspectsandqueries;

import be.imgn.ecs.Without;

public class Weather {
    @Climate
    @Without(Frozen.class)
    void warm(Temperature temperature) {
        temperature.degrees(temperature.degrees() + 1);
    }
}
