package be.imgn.ecs.docs.examples.aspectsandqueries;

import org.jspecify.annotations.Nullable;

public class Cooling {
    @Climate
    void cool(Temperature temperature, @Nullable Insulation insulation) {
        float loss = insulation == null ? 2 : 2 * insulation.factor();
        temperature.degrees(temperature.degrees() - loss);
    }
}
