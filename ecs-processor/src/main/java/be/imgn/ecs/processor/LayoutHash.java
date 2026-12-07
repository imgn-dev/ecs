package be.imgn.ecs.processor;

import java.nio.charset.StandardCharsets;

/// The layout hash of a component: 64-bit FNV-1a over the UTF-8 bytes of `relation\n` or `component\n`, then the
/// component's `LAYOUT` string, the published layout of its columns. A system or an observer records the hash of each
/// component it was compiled against, and engine build compares it with the hash of the component on the path.
final class LayoutHash {

    private static final long OFFSET_BASIS = 0xcbf29ce484222325L;
    private static final long PRIME = 0x100000001b3L;
    private static final int BYTE = 0xff;

    private LayoutHash() {}

    /// Returns the layout hash of a component.
    ///
    /// @param relation whether the component is a relationship
    /// @param layout its `LAYOUT` string
    static long of(boolean relation, String layout) {
        var hash = OFFSET_BASIS;
        for (var b : ((relation ? "relation\n" : "component\n") + layout).getBytes(StandardCharsets.UTF_8)) {
            hash ^= b & BYTE;
            hash *= PRIME;
        }
        return hash;
    }

    /// Returns the Java literal of a hash, such as `0x3c1f6a2be8d0947fL`.
    static String literal(long hash) {
        return String.format("0x%016xL", hash);
    }
}
