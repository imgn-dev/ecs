package be.imgn.ecs;

import java.io.IOException;

/// Thrown when a snapshot or a written template cannot be loaded: a bad header or format number, a count or index
/// outside its bounds, a column whose type changed other than by a widening primitive conversion, an enum type
/// renamed, or an enum constant used by a row that no longer exists.
///
/// A load that throws it leaves the world as it was before the call.
///
/// @since 0.1.0
public final class SnapshotFormatException extends IOException {

    private static final long serialVersionUID = 1L;

    /// Creates the exception.
    ///
    /// @param message what is wrong with the snapshot
    /// @since 0.1.0
    public SnapshotFormatException(String message) {
        super(message);
    }
}
