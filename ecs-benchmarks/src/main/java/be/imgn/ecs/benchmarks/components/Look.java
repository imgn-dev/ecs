package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// `TemplateBenchmark`'s sprite, with a reference member, in the accessor shape.
@Component
public interface Look {
    /// Returns the image's name.
    ///
    /// @return the image's name
    String image();

    /// Sets the image's name.
    ///
    /// @param image the image's name
    void image(String image);
}
