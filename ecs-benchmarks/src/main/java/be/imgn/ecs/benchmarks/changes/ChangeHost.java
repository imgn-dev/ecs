package be.imgn.ecs.benchmarks.changes;

import be.imgn.ecs.Added;
import be.imgn.ecs.Changed;
import be.imgn.ecs.Cursor;
import be.imgn.ecs.Delta;
import be.imgn.ecs.Query;
import be.imgn.ecs.Read;
import be.imgn.ecs.Store;
import be.imgn.ecs.benchmarks.components.Drift;
import be.imgn.ecs.benchmarks.components.DriftFields;
import be.imgn.ecs.benchmarks.components.Fresh;
import be.imgn.ecs.benchmarks.components.Glide;
import be.imgn.ecs.benchmarks.components.GlideFields;
import be.imgn.ecs.benchmarks.components.Spot;
import be.imgn.ecs.benchmarks.components.SpotFields;
import be.imgn.ecs.benchmarks.components.Vitality;
import be.imgn.ecs.benchmarks.components.VitalityFields;
import be.imgn.inject.Inject;
import be.imgn.inject.Singleton;
import org.jspecify.annotations.Nullable;

/// The systems of `ChangeDetectionBenchmark`: W1's `move` writing a tracked `Spot` or an untracked `Glide`, readers
/// filtered on `Spot`'s changes or `Fresh`'s additions and their unfiltered twins, a filtered query, store writers,
/// and the never-ticked readers that make `Spot`, `Vitality` and their field twins tracked.
@Singleton
final class ChangeHost {
    private double sum;
    private long[] entities = new long[0];
    private long[] fieldEntities = new long[0];
    private int points;
    private @Nullable Spot spot;
    private @Nullable SpotFields spotFields;
    private @Nullable Vitality vitality;
    private @Nullable VitalityFields vitalityFields;

    @Inject
    ChangeHost() {}

    /// The values the queries read into and the store writers write from.
    void values(Spot spot, SpotFields spotFields, Vitality vitality, VitalityFields vitalityFields) {
        this.spot = spot;
        this.spotFields = spotFields;
        this.vitality = vitality;
        this.vitalityFields = vitalityFields;
    }

    double sum() {
        return sum;
    }

    /// Adds what a hand-written reader read to the sum the readers keep.
    void add(double read) {
        sum += read;
    }

    /// The entities the store writers write, in the order they write them, for each shape.
    void writes(long[] entities, long[] fieldEntities) {
        this.entities = entities.clone();
        this.fieldEntities = fieldEntities.clone();
    }

    long[] entities(boolean fields) {
        return fields ? fieldEntities : entities;
    }

    /// The next value the store writers write: a new one each tick, so every write changes.
    int nextPoints() {
        return ++points;
    }

    static void move(Spot spot, Drift drift, float delta) {
        spot.x(spot.x() + drift.dx() * delta);
        spot.y(spot.y() + drift.dy() * delta);
    }

    static void move(SpotFields spot, DriftFields drift, float delta) {
        spot.x += drift.dx * delta;
        spot.y += drift.dy * delta;
    }

    // Never ticked: they make Spot, Vitality and their field twins tracked in every engine of this module.
    @Groups.Untick
    @Changed({Spot.class, Vitality.class})
    void trackAccessors() {}

    @Groups.Untick
    @Changed({SpotFields.class, VitalityFields.class})
    void trackFields() {}

    @Groups.WriteTrackedAccessor
    void moveTracked(Spot spot, @Read Drift drift, @Delta float delta) {
        move(spot, drift, delta);
    }

    @Groups.WriteTrackedField
    void moveTrackedFields(SpotFields spot, @Read DriftFields drift, @Delta float delta) {
        move(spot, drift, delta);
    }

    @Groups.WriteUntrackedAccessor
    void moveUntracked(Glide glide, @Read Drift drift, @Delta float delta) {
        glide.x(glide.x() + drift.dx() * delta);
        glide.y(glide.y() + drift.dy() * delta);
    }

    @Groups.WriteUntrackedField
    void moveUntrackedFields(GlideFields glide, @Read DriftFields drift, @Delta float delta) {
        glide.x += drift.dx * delta;
        glide.y += drift.dy * delta;
    }

    @Groups.ChangedAccessor
    @Changed(Spot.class)
    void readChanged(@Read Spot spot) {
        sum += spot.x();
    }

    @Groups.ChangedField
    @Changed(SpotFields.class)
    void readChangedFields(@Read SpotFields spot) {
        sum += spot.x;
    }

    @Groups.AddedAccessor
    @Added(Fresh.class)
    void readAdded(@Read Spot spot) {
        sum += spot.x();
    }

    @Groups.AddedField
    @Added(Fresh.class)
    void readAddedFields(@Read SpotFields spot) {
        sum += spot.x;
    }

    @Groups.UnfilteredAccessor
    void readAll(@Read Spot spot) {
        sum += spot.x();
    }

    @Groups.UnfilteredField
    void readAllFields(@Read SpotFields spot) {
        sum += spot.x;
    }

    @Groups.QueryAccessor
    void readQuery(@Changed(Spot.class) Query changed, @Read Store<Spot> spots) {
        var into = spot;
        if (into != null) {
            try (Cursor cursor = changed.cursor()) {
                while (cursor.next()) {
                    spots.read(cursor, into);
                    sum += into.x();
                }
            }
        }
    }

    @Groups.QueryField
    void readQueryFields(@Changed(SpotFields.class) Query changed, @Read Store<SpotFields> spots) {
        var into = spotFields;
        if (into != null) {
            try (Cursor cursor = changed.cursor()) {
                while (cursor.next()) {
                    spots.read(cursor, into);
                    sum += into.x;
                }
            }
        }
    }

    @Groups.StoreWriteAccessor
    void writeStore(Store<Vitality> vitalities) {
        var into = vitality;
        if (into != null) {
            into.points(nextPoints());
            for (var entity : entities) {
                vitalities.write(entity, into);
            }
        }
    }

    @Groups.StoreWriteField
    void writeStoreFields(Store<VitalityFields> vitalities) {
        var into = vitalityFields;
        if (into != null) {
            into.points = nextPoints();
            for (var entity : fieldEntities) {
                vitalities.write(entity, into);
            }
        }
    }
}
