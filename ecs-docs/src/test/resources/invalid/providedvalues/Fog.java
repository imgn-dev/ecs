package be.imgn.ecs.docs.examples.providedvalues;

public class Fog {
    @PreFrame
    @RenderAlpha
    double renderAlpha() {
        return 0.5;
    }
}
