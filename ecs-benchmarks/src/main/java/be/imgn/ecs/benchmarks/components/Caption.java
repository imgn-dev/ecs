package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.Component;

/// A component holding a 16-character string, `SnapshotBenchmark`'s `writeStrings` and `readStrings`.
@Component
public interface Caption {

    /// Returns the text.
    ///
    /// @return the text
    String text();

    /// Sets the text.
    ///
    /// @param text the text
    void text(String text);
}
