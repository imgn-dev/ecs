package be.imgn.ecs.spi;

/// Comparisons of change stamps, values of the world's change counter, which wraps around: a stamp is compared with
/// a recent one, never with a value more than 2^31 - 1 advances away, which the world's clamp guarantees.
///
/// @since 0.1.0
public final class Stamps {

    private Stamps() {}

    /// Tells whether a stamp is newer than another.
    ///
    /// @param stamp the stamp
    /// @param since the stamp to compare it with
    /// @return `true` if `stamp` comes after `since`
    /// @since 0.1.0
    public static boolean newer(int stamp, int since) {
        return stamp - since > 0;
    }

    /// Tells whether a stamp lies strictly between two others, with one unsigned comparison.
    ///
    /// @param stamp the stamp
    /// @param since the start of the window, excluded
    /// @param until the end of the window, excluded, after `since`
    /// @return `true` if `since < stamp < until`
    /// @since 0.1.0
    public static boolean within(int stamp, int since, int until) {
        return Integer.compareUnsigned(stamp - since - 1, until - since - 1) < 0;
    }
}
