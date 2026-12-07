package be.imgn.ecs.tests.changes;

import be.imgn.ecs.Changed;
import be.imgn.ecs.Query;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Position;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import java.util.ArrayList;
import java.util.List;

/// Reads a change-filtered `Query` parameter (its `count()`, `contains()` and cursor), writes `Position` through its
/// own store, then reads the query again in the same run.
@Singleton
public final class Survey {

    private final Position scratch;
    private final List<Answer> answers = new ArrayList<>();
    private long[] probes = {};
    private long[] writes = {};

    /// Creates the host.
    ///
    /// @param world the world, for a detached position
    @Inject
    public Survey(World world) {
        scratch = world.newValue(Position.class);
    }

    /// Sets the entities probed with `contains()`.
    ///
    /// @param entities the entities
    public void probes(long... entities) {
        probes = entities.clone();
    }

    /// Sets the entities whose abscissa `survey` raises between its two readings of the query, on its next runs.
    ///
    /// @param entities the entities
    public void writes(long... entities) {
        writes = entities.clone();
    }

    /// Returns the answers read since the last call, two per run, and forgets them.
    ///
    /// @return the answers, before and after the writes of each run
    public List<Answer> answers() {
        var taken = List.copyOf(answers);
        answers.clear();
        return taken;
    }

    @Surveying
    void survey(@Changed(Position.class) Query moved, Store<Position> positions) {
        answers.add(answer(moved));
        for (var entity : writes) {
            positions.read(entity, scratch);
            scratch.x(scratch.x() + 1);
            positions.write(entity, scratch);
        }
        answers.add(answer(moved));
    }

    private Answer answer(Query query) {
        var rows = new ArrayList<Long>();
        for (var cursor = query.cursor(); cursor.next(); ) {
            rows.add(cursor.entity());
        }
        var contained = new ArrayList<Long>();
        for (var probe : probes) {
            if (query.contains(probe)) {
                contained.add(probe);
            }
        }
        return new Answer(query.count(), rows, contained);
    }

    /// What the query answered at one point of a run.
    ///
    /// @param count what `count()` returned
    /// @param rows the entities the cursor returned, in order
    /// @param contained the probed entities `contains()` accepted, in probe order
    public record Answer(int count, List<Long> rows, List<Long> contained) {}
}
