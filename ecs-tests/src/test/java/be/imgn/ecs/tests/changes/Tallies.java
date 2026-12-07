package be.imgn.ecs.tests.changes;

import be.imgn.ecs.Added;
import be.imgn.ecs.After;
import be.imgn.ecs.Changed;
import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.Flush;
import be.imgn.ecs.Query;
import be.imgn.ecs.Store;
import be.imgn.ecs.tests.changes.components.Body;
import be.imgn.ecs.tests.changes.components.Meter;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Position;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The zero-allocation workload of change detection, counting what it sees: stamping write-backs through fields
/// (`stir`) and accessors (`nudge`), a `@Changed` reader, a change-filtered `Query` parameter whose system writes
/// `Health` through its store, and a `@Flush` toggling and overwriting `Body` before an `@Added` reader.
@Singleton
public final class Tallies {

    private final Body body = new Body();
    private final Health scratch = new Health();
    private long[] toggled = {};
    private long overwritten;
    private long written;
    private int meters;
    private int scanned;
    private int bodies;

    /// Creates the host.
    @Inject
    public Tallies() {}

    /// Sets the entities whose `Body` the `@Flush` toggles, the one it overwrites and the one `scan` writes.
    ///
    /// @param toggled the entities gaining or losing a body on every run
    /// @param overwritten the entity whose body is overwritten on every run
    /// @param written the entity whose health `scan` raises on every run
    public void targets(long[] toggled, long overwritten, long written) {
        this.toggled = toggled.clone();
        this.overwritten = overwritten;
        this.written = written;
    }

    /// Returns how many changed meters `countMeters` saw.
    ///
    /// @return the count, over every run
    public int meters() {
        return meters;
    }

    /// Returns how many moved entities `scan`'s query returned.
    ///
    /// @return the count, over every run
    public int scanned() {
        return scanned;
    }

    /// Returns how many added bodies `countBodies` saw.
    ///
    /// @return the count, over every run
    public int bodies() {
        return bodies;
    }

    @Tally
    void stir(Meter meter) {
        meter.level += 1;
    }

    @Tally
    void nudge(Position position) {
        position.x(position.x() + 1);
    }

    @Tally
    @Changed(Meter.class)
    @After(method = "stir")
    void countMeters(@EntityId long entity) {
        meters++;
    }

    @Tally
    @After(method = "nudge")
    void scan(@Changed(Position.class) Query moved, Store<Health> healths) {
        for (var cursor = moved.cursor(); cursor.next(); ) {
            scanned++;
        }
        healths.read(written, scratch);
        scratch.points++;
        healths.write(written, scratch);
    }

    @Tally
    @Flush
    void reshape(Commands commands, Store<Body> bodies) {
        for (var entity : toggled) {
            if (bodies.has(entity)) {
                bodies.remove(commands, entity);
            } else {
                bodies.add(commands, entity, body);
            }
        }
        bodies.add(commands, overwritten, body);
    }

    @Tally
    @Added(Body.class)
    @After(method = "reshape")
    void countBodies(@EntityId long entity) {
        bodies++;
    }
}
