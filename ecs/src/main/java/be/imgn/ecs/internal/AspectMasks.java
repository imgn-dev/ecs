package be.imgn.ecs.internal;

import be.imgn.ecs.spi.Table;
import java.util.BitSet;
import java.util.function.IntFunction;
import org.jspecify.annotations.Nullable;

/// An aspect resolved against a world: its required, excluded and alternative components as bit masks over
/// component ids, `any` being `null` when the aspect has no alternatives.
final class AspectMasks {

    private final long[] all;
    private final long[] none;
    private final long @Nullable [] any;

    private AspectMasks(long[] all, long[] none, long @Nullable [] any) {
        this.all = all;
        this.none = none;
        this.any = any;
    }

    /// Resolves an aspect whose components are already component ids.
    ///
    /// @param all the ids of the required components
    /// @param none the ids of the excluded components
    /// @param any the ids of the alternatives, empty if there are none
    /// @param name the name of a component id, for messages
    /// @param componentCount the world's number of components
    /// @param query whether the aspect is a query's, which needs a requirement: a system's aspect without one
    /// matches every table
    /// @throws IllegalArgumentException if a query's aspect has no requirement, or if the aspect can never match
    static AspectMasks of(
            BitSet all, BitSet none, BitSet any, IntFunction<String> name, int componentCount, boolean query) {
        if (query && all.isEmpty() && any.isEmpty()) {
            throw new IllegalArgumentException("An aspect needs a requirement, a required component or alternatives:"
                    + " without one it would match every entity");
        }
        var both = (BitSet) all.clone();
        both.and(none);
        if (!both.isEmpty()) {
            throw new IllegalArgumentException(
                    "The aspect can never match: " + name.apply(both.nextSetBit(0)) + " is both required and excluded");
        }
        var open = (BitSet) any.clone();
        open.andNot(none);
        if (!any.isEmpty() && open.isEmpty()) {
            throw new IllegalArgumentException("The aspect can never match: every alternative is excluded");
        }
        var length = (componentCount + Long.SIZE - 1) / Long.SIZE;
        return new AspectMasks(mask(all, length), mask(none, length), any.isEmpty() ? null : mask(any, length));
    }

    long[] all() {
        return all;
    }

    long[] none() {
        return none;
    }

    long @Nullable [] any() {
        return any;
    }

    /// Tells whether a table matches.
    boolean matches(Table table) {
        return table.matches(all, none, any);
    }

    private static long[] mask(BitSet ids, int length) {
        var mask = new long[length];
        var words = ids.toLongArray();
        System.arraycopy(words, 0, mask, 0, words.length);
        return mask;
    }
}
