package be.imgn.ecs.tests.values;

import be.imgn.inject.Inject;

/// The vision's provider of the render alpha, in the phase before the render-like group.
public final class Interpolation {

    private final FixedStep step;

    /// Creates the host.
    ///
    /// @param step the fixed update step
    @Inject
    public Interpolation(FixedStep step) {
        this.step = step;
    }

    @PreFrame
    @RenderAlpha
    float renderAlpha() {
        return step.remainder() / step.length();
    }
}
