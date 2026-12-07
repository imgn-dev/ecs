package be.imgn.ecs.tests.parallel;

import be.imgn.ecs.Commands;
import be.imgn.ecs.Parallel;
import be.imgn.ecs.Read;
import be.imgn.ecs.tests.parallel.components.Grain;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import org.jspecify.annotations.Nullable;

/// Systems of `@Chunks` running scripts a test sets, to pass provisional handles between the chunks of a `@Parallel`
/// node, `pass`, over every grain row; and the scripts of [Earlier] and [Later], two systems with no edge.
@Singleton
public final class Handoff {

    private volatile @Nullable RowScript rows;
    private volatile @Nullable Script alpha;
    private volatile @Nullable Script beta;

    /// Creates the host.
    @Inject
    public Handoff() {}

    /// Sets what `pass` runs on each row.
    ///
    /// @param rows the script, or `null` for nothing
    public void rows(@Nullable RowScript rows) {
        this.rows = rows;
    }

    /// Sets what `alpha` and `beta` run.
    ///
    /// @param alpha the script of `alpha`, or `null` for nothing
    /// @param beta the script of `beta`, or `null` for nothing
    public void systems(@Nullable Script alpha, @Nullable Script beta) {
        this.alpha = alpha;
        this.beta = beta;
    }

    @Chunks
    @Parallel
    void pass(@Read Grain grain, Commands commands) {
        var script = rows;
        if (script != null) {
            script.row(grain.value(), commands);
        }
    }

    void alpha(Commands commands) {
        run(alpha, commands);
    }

    void beta(Commands commands) {
        run(beta, commands);
    }

    private static void run(@Nullable Script script, Commands commands) {
        if (script != null) {
            script.run(commands);
        }
    }

    /// What `pass` runs on a row.
    @FunctionalInterface
    public interface RowScript {

        /// Runs on a row.
        ///
        /// @param grain the row's grain value
        /// @param commands the chunk's buffer
        void row(int grain, Commands commands);
    }

    /// What `alpha` or `beta` runs.
    @FunctionalInterface
    public interface Script {

        /// Runs once per tick.
        ///
        /// @param commands the system's buffer
        void run(Commands commands);
    }
}
