package be.imgn.ecs.tests.snapshots;

import be.imgn.ecs.Added;
import be.imgn.ecs.Changed;
import be.imgn.ecs.Commands;
import be.imgn.ecs.EntityId;
import be.imgn.ecs.OnAdd;
import be.imgn.ecs.OnCreate;
import be.imgn.ecs.OnDestroy;
import be.imgn.ecs.OnRemove;
import be.imgn.ecs.Read;
import be.imgn.ecs.Standalone;
import be.imgn.ecs.Store;
import be.imgn.ecs.World;
import be.imgn.ecs.Writes;
import be.imgn.ecs.tests.snapshots.components.Anchor;
import be.imgn.ecs.tests.snapshots.components.Cue;
import be.imgn.ecs.tests.snapshots.components.Gauge;
import be.imgn.ecs.tests.snapshots.components.Hue;
import be.imgn.ecs.tests.snapshots.components.Sealed;
import be.imgn.inject.Inject;

/// Recording observers and change-filtered systems of loaded entities, the throwing observer behind its switch, a
/// standalone consumer of the provided weather, and the scripted system and observer.
public final class Archivists {

    private final Archive archive;

    /// Creates the host.
    ///
    /// @param archive the archive
    @Inject
    public Archivists(Archive archive) {
        this.archive = archive;
    }

    @OnCreate
    void created(@Read Gauge gauge, @EntityId long entity) {
        archive.add("create " + entity + " " + gauge.count);
    }

    @OnAdd
    void added(@Read Gauge gauge, @EntityId long entity, Commands commands, Store<Sealed> seals) {
        if (archive.isFailing()) {
            throw new IllegalStateException("The gauge observer fails on " + entity);
        }
        archive.add("add Gauge " + entity + " " + gauge.count);
        seals.add(commands, entity);
    }

    @OnAdd
    void tinted(@Read Hue hue, @EntityId long entity) {
        archive.add("add Hue " + entity + " " + hue.red());
    }

    @OnAdd
    void anchored(@Read Anchor anchor, @EntityId long entity) {
        archive.add("add Anchor " + entity + " " + anchor.target);
    }

    @OnRemove
    void removed(@Read Gauge gauge, @EntityId long entity) {
        archive.add("remove Gauge " + entity + " " + gauge.count);
    }

    @OnDestroy
    void destroyed(@Read Gauge gauge, @EntityId long entity) {
        archive.add("destroy " + entity + " " + gauge.count);
    }

    @OnAdd(Cue.class)
    void cued(World world) {
        archive.run(world);
    }

    @Snapshotting
    @Changed(Gauge.class)
    @Writes(Archive.class)
    void changed(@Read Gauge gauge, @EntityId long entity) {
        archive.add("changed " + entity + " " + gauge.count);
    }

    @Snapshotting
    @Added(Hue.class)
    @Writes(Archive.class)
    void tintedSince(@Read Hue hue, @EntityId long entity) {
        archive.add("added Hue " + entity);
    }

    @Standalone
    void forecast(@Weather String weather) {
        archive.add("weather " + weather);
    }

    @Snapshotting
    @Writes(Archive.class)
    void scripted(World world) {
        archive.run(world);
    }
}
