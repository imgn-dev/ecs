package be.imgn.ecs.tests.observers;

import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.OnCreate;
import be.imgn.ecs.OnDestroy;
import be.imgn.ecs.OnRemove;
import be.imgn.ecs.Query;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.With;
import be.imgn.ecs.Without;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.components.Ember;
import be.imgn.ecs.tests.components.Kindle;
import be.imgn.ecs.tests.components.Spark;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;

/// The observer allocation workload: every tick a system lights a new spark, douses the oldest one and destroys the
/// oldest ember, so all four events fire; dousing captures the spark and cascades into a second pass that leaves an
/// ember; additions consume a provided value; kindling between ticks goes through the world and a store.
@Singleton
public final class Embers {

    private final Spark spark;
    private int heat;
    private int created;
    private int added;
    private int removed;
    private int destroyed;
    private int glowed;
    private int kindled;
    private int snuffed;
    private long heard;

    /// Creates the host.
    ///
    /// @param world the world, for the value the system lights sparks with
    @Inject
    public Embers(World world) {
        spark = world.newValue(Spark.class);
        spark.energy = 3;
    }

    @Cycle
    @Heat
    int heat() {
        return ++heat;
    }

    @Cycle
    void churn(
            Commands commands,
            Store<Spark> sparks,
            @With(Spark.class) Query burning,
            @With(Ember.class) @Without(Spark.class) Query spent) {
        sparks.add(commands, commands.create(), spark);
        try (var cursor = burning.cursor()) {
            if (cursor.next()) {
                sparks.remove(commands, cursor.entity());
            }
        }
        try (var cursor = spent.cursor()) {
            if (cursor.next()) {
                commands.destroy(cursor.entity());
            }
        }
    }

    @OnCreate
    void lit(@Read Spark spark) {
        created++;
    }

    @OnAdd
    void sparked(@Read Spark spark, @Heat int heat) {
        added++;
        heard += heat;
    }

    @OnRemove
    void doused(@Read Spark spark, @EntityId long entity, World world, Commands commands, Store<Ember> embers) {
        removed += spark.energy;
        if (world.isAlive(entity)) {
            embers.add(commands, entity);
        }
    }

    @OnAdd(Ember.class)
    void glowed() {
        glowed++;
    }

    @OnDestroy
    @With(Ember.class)
    void burnt() {
        destroyed++;
    }

    @OnAdd(Kindle.class)
    void kindled() {
        kindled++;
    }

    @OnRemove(Kindle.class)
    void snuffed() {
        snuffed++;
    }

    /// Returns how many times each event fired, in the order created, added, removed energy, destroyed, glowed,
    /// kindled, snuffed.
    ///
    /// @return the counts
    public int[] counts() {
        return new int[] {created, added, removed, destroyed, glowed, kindled, snuffed};
    }

    /// Returns the sum of the heat the additions heard.
    ///
    /// @return the sum
    public long heard() {
        return heard;
    }
}
