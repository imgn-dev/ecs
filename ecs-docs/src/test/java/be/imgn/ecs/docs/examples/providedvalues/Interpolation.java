package be.imgn.ecs.docs.examples.providedvalues;

import be.imgn.ecs.Delta;

public class Interpolation {
    private static final float STEP = 1f / 60;

    private float pending;

    @PreFrame
    @RenderAlpha
    float renderAlpha(@Delta float delta) {
        pending = (pending + delta) % STEP;
        return pending / STEP;
    }
}
