package be.imgn.ecs.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Engine;
import be.imgn.ecs.Query;
import be.imgn.ecs.World;
import be.imgn.ecs.tests.changes.Arrivals;
import be.imgn.ecs.tests.changes.Arrive;
import be.imgn.ecs.tests.changes.Breeze;
import be.imgn.ecs.tests.changes.Brittle;
import be.imgn.ecs.tests.changes.Clerk;
import be.imgn.ecs.tests.changes.Clinic;
import be.imgn.ecs.tests.changes.Combine;
import be.imgn.ecs.tests.changes.Combos;
import be.imgn.ecs.tests.changes.Fight;
import be.imgn.ecs.tests.changes.Fragile;
import be.imgn.ecs.tests.changes.Fragility;
import be.imgn.ecs.tests.changes.HealthBars;
import be.imgn.ecs.tests.changes.Hunt;
import be.imgn.ecs.tests.changes.Injuries;
import be.imgn.ecs.tests.changes.Look;
import be.imgn.ecs.tests.changes.Lookers;
import be.imgn.ecs.tests.changes.Mirror;
import be.imgn.ecs.tests.changes.Paint;
import be.imgn.ecs.tests.changes.Painter;
import be.imgn.ecs.tests.changes.Physics;
import be.imgn.ecs.tests.changes.Records;
import be.imgn.ecs.tests.changes.Reflect;
import be.imgn.ecs.tests.changes.Refresh;
import be.imgn.ecs.tests.changes.Sentries;
import be.imgn.ecs.tests.changes.SpatialGrid;
import be.imgn.ecs.tests.changes.Survey;
import be.imgn.ecs.tests.changes.Survey.Answer;
import be.imgn.ecs.tests.changes.Surveying;
import be.imgn.ecs.tests.changes.Vigil;
import be.imgn.ecs.tests.changes.Ward;
import be.imgn.ecs.tests.changes.Weathervane;
import be.imgn.ecs.tests.changes.components.Body;
import be.imgn.ecs.tests.changes.components.HealthBar;
import be.imgn.ecs.tests.changes.components.Hunter;
import be.imgn.ecs.tests.changes.components.Label;
import be.imgn.ecs.tests.changes.components.Meter;
import be.imgn.ecs.tests.changes.components.Prey;
import be.imgn.ecs.tests.components.Health;
import be.imgn.ecs.tests.components.Position;
import be.imgn.inject.Injector;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/// Change detection end to end: `@Changed` and `@Added` systems in groups of their own, the stamps written by
/// write-backs, stores and adds, `Query` parameters and `world.query` passes.
class ChangeDetectionTest {

    private static final int ZERO = Float.floatToRawIntBits(0f);
    private static final int NEGATIVE_ZERO = Float.floatToRawIntBits(-0f);
    private static final int ONE = Float.floatToRawIntBits(1f);
    private static final int NAN = 0x7fc0_0000;
    private static final int OTHER_NAN = 0x7fc0_0001;

    private final Injector injector = Injectors.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void aReaderAfterTheWriterSeesItsChangeInTheSameTickAndOneBeforeItInTheNextEachOnce() {
        var ward = injector.getInstance(Ward.class);
        var clinic = engine.systems(Clinic.class);
        var a = patient(10);
        var b = patient(20);
        var c = patient(30);

        clinic.tick(1);
        assertThat(ward.early().take()).as("first run").containsExactly(a, b, c);
        assertThat(ward.late().take()).as("first run").containsExactly(a, b, c);

        ward.prescribe(b);
        clinic.tick(1);
        assertThat(ward.early().take()).isEmpty();
        assertThat(ward.late().take()).containsExactly(b);

        ward.prescribe();
        clinic.tick(1);
        assertThat(ward.early().take()).containsExactly(b);
        assertThat(ward.late().take()).isEmpty();

        clinic.tick(1);
        assertThat(ward.early().take()).isEmpty();
        assertThat(ward.late().take()).isEmpty();
        assertThat(points(b)).isEqualTo(21);
    }

    @Test
    void aSystemNeverSeesItsOwnWrites() {
        var mirror = injector.getInstance(Mirror.class);
        var reflect = engine.systems(Reflect.class);
        var a = patient(1);
        var b = patient(2);

        reflect.tick(1);
        assertThat(mirror.seen().take()).containsExactly(a, b);
        reflect.tick(1);
        reflect.tick(1);

        assertThat(mirror.seen().take()).isEmpty();
        assertThat(points(a)).isEqualTo(2);
        assertThat(points(b)).isEqualTo(3);
    }

    @Test
    void aStoreParameterStampsItsOwnersStartAndAKeptStoreNeverStamps() {
        var clerk = injector.getInstance(Clerk.class);
        var records = engine.systems(Records.class);
        var a = patient(10);
        var b = patient(20);
        records.tick(1);
        assertThat(clerk.reviewed().take()).as("first run").containsExactly(a, b);
        assertThat(clerk.admitted().take()).as("first run").containsExactly(a, b);

        // A write through the parameter store in its owner's run is seen by the reader after it, once.
        clerk.targets(a);
        records.tick(1);
        clerk.targets();
        assertThat(clerk.reviewed().take()).containsExactly(a);
        records.tick(1);
        assertThat(clerk.reviewed().take()).isEmpty();
        assertThat(points(a)).isEqualTo(20);

        // The kept store refuses writes from another system's run, and stamps nothing.
        write(b, 25);
        clerk.writeFromReview(true);
        records.tick(1);
        clerk.writeFromReview(false);
        assertThat(clerk.reviewed().take()).containsExactly(b);
        assertThat(clerk.refusals()).hasSize(1);
        assertThat(points(b)).isEqualTo(25);
        records.tick(1);
        assertThat(clerk.reviewed().take()).isEmpty();

        // And between ticks.
        var health = world.newValue(Health.class);
        health.points = 99;
        assertThatThrownBy(() -> clerk.kept().write(a, health)).isInstanceOf(IllegalStateException.class);
        records.tick(1);
        assertThat(clerk.reviewed().take()).isEmpty();
        assertThat(points(a)).isEqualTo(20);

        // The same write through the world's store is seen on the next run.
        write(a, 99);
        records.tick(1);
        assertThat(clerk.reviewed().take()).containsExactly(a);

        // An immediate add through the kept store between ticks is seen by both readers on their next run.
        var c = world.create();
        health.points = 5;
        clerk.kept().add(c, health);
        records.tick(1);
        assertThat(clerk.admitted().take()).containsExactly(c);
        assertThat(clerk.reviewed().take()).containsExactly(c);
    }

    // Round one sets NaN where the second round writes NaN again: the same bits do not stamp, another payload does.
    @Test
    void writeBacksStampOnlyChangedBitsInBothShapes() {
        var painter = injector.getInstance(Painter.class);
        var lookers = injector.getInstance(Lookers.class);
        var paint = engine.systems(Paint.class);
        var look = engine.systems(Look.class);
        var entities = painted(4);
        look.tick(1);
        lookers.meters().take();
        lookers.positions().take();

        for (var entity : List.of(entities[2], entities[3])) {
            painter.level(entity, NAN);
            painter.abscissa(entity, NAN);
        }
        paint.tick(1);
        look.tick(1);
        assertThat(painter.painted()).containsExactly(entities[2], entities[3]);
        assertThat(painter.shifted()).containsExactly(entities[2], entities[3]);
        assertThat(lookers.meters().take()).containsExactly(entities[2], entities[3]);
        assertThat(lookers.positions().take()).containsExactly(entities[2], entities[3]);

        painter.clear();
        var bits = new int[] {ZERO, NEGATIVE_ZERO, OTHER_NAN, NAN};
        for (var i = 0; i < 4; i++) {
            painter.level(entities[i], bits[i]);
            painter.abscissa(entities[i], bits[i]);
        }
        paint.tick(1);
        look.tick(1);

        assertThat(painter.painted()).containsExactly(entities[0], entities[1], entities[2], entities[3]);
        assertThat(painter.shifted()).containsExactly(entities[0], entities[1], entities[2], entities[3]);
        assertThat(lookers.meters().take()).containsExactly(entities[1], entities[2]);
        assertThat(lookers.positions().take()).containsExactly(entities[1], entities[2]);
    }

    // The field write-back of the row a system threw on never ran; an accessor write made before the throw persists,
    // and the catch stamps it. The reader in another group, ticked afterwards, sees exactly the rows changed.
    @Test
    void aWriterThrowingPartwayThroughATableStampsTheRowsItChanged() {
        var painter = injector.getInstance(Painter.class);
        var lookers = injector.getInstance(Lookers.class);
        var paint = engine.systems(Paint.class);
        var look = engine.systems(Look.class);
        var entities = painted(4);
        look.tick(1);
        lookers.meters().take();
        lookers.positions().take();

        painter.level(entities[0], ONE);
        painter.level(entities[2], ONE);
        painter.level(entities[3], ONE);
        painter.failPaintAt(entities[2]);
        assertThatThrownBy(() -> paint.tick(1)).hasMessage("paint failed at " + entities[2]);
        look.tick(1);
        assertThat(painter.painted()).containsExactly(entities[0], entities[2]);
        assertThat(lookers.meters().take()).containsExactly(entities[0]);
        var meter = world.newValue(Meter.class);
        world.store(Meter.class).read(entities[2], meter);
        assertThat(meter.level).isZero();

        painter.clear();
        painter.abscissa(entities[0], ONE);
        painter.abscissa(entities[2], ONE);
        painter.abscissa(entities[3], ONE);
        painter.failShiftAt(entities[2]);
        assertThatThrownBy(() -> paint.tick(1)).hasMessage("shift failed at " + entities[2]);
        look.tick(1);
        assertThat(painter.shifted()).containsExactly(entities[0], entities[2]);
        assertThat(lookers.positions().take()).containsExactly(entities[0], entities[2]);
        var position = world.newValue(Position.class);
        world.store(Position.class).read(entities[2], position);
        assertThat(position.x()).isEqualTo(1f);
        world.store(Position.class).read(entities[3], position);
        assertThat(position.x()).isZero();
    }

    @Test
    void theComparingStoreWriteOfAGeneratedStoreStampsOnlyChanges() {
        var lookers = injector.getInstance(Lookers.class);
        var look = engine.systems(Look.class);
        var meters = world.store(Meter.class);
        var entities = painted(5);
        look.tick(1);
        lookers.meters().take();
        var meter = world.newValue(Meter.class);
        var label = new Label("crate");

        meters.read(entities[2], meter);
        meter.level = Float.intBitsToFloat(NAN);
        meters.write(entities[2], meter);
        meters.read(entities[4], meter);
        meter.label = label;
        meters.write(entities[4], meter);
        look.tick(1);
        assertThat(lookers.meters().take()).containsExactly(entities[2], entities[4]);

        meters.read(entities[0], meter);
        meter.level = 0f;
        meters.write(entities[0], meter);
        meters.read(entities[1], meter);
        meter.level = -0f;
        meters.write(entities[1], meter);
        meters.read(entities[2], meter);
        meter.level = Float.intBitsToFloat(OTHER_NAN);
        meters.write(entities[2], meter);
        meters.read(entities[3], meter);
        meter.total = 1;
        meters.write(entities[3], meter);
        meters.read(entities[4], meter);
        meter.label = new Label(label.text());
        meters.write(entities[4], meter);
        look.tick(1);
        assertThat(lookers.meters().take()).containsExactly(entities[1], entities[2], entities[3], entities[4]);

        for (var entity : entities) {
            meters.read(entity, meter);
            meters.write(entity, meter);
        }
        look.tick(1);
        assertThat(lookers.meters().take()).isEmpty();
    }

    @Test
    void aStoreWriteWhoseGetterThrowsLeavesTheRowAsItWas() {
        var entity = world.create();
        var position = world.newValue(Position.class);
        position.x(1f);
        position.y(2f);
        world.add(entity, position);
        var moved = world.query(Aspect.with().changed(Position.class));
        var positions = world.store(Position.class);
        var broken = new BrokenPosition();

        assertThatThrownBy(() -> positions.write(entity, broken))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("broken getter");

        positions.read(entity, position);
        assertThat(position.x()).as("no member written").isEqualTo(1f);
        assertThat(position.y()).isEqualTo(2f);
        assertThat(moved.count()).isZero();
    }

    @Test
    void aReaderTickedAtAnotherRateSeesEveryChangeSinceItLastRan() {
        var injuries = injector.getInstance(Injuries.class);
        var bars = injector.getInstance(HealthBars.class);
        var fight = engine.systems(Fight.class);
        var refresh = engine.systems(Refresh.class);
        var a = barred(10);
        var b = barred(20);
        var c = barred(30);
        refresh.tick(1);
        assertThat(bars.refreshed().take()).as("first run").containsExactly(a, b, c);

        injuries.victims(a);
        fight.tick(1);
        injuries.victims(b);
        fight.tick(1);
        injuries.victims();
        fight.tick(1);
        refresh.tick(1);
        assertThat(bars.refreshed().take()).containsExactly(a, b);
        var bar = world.newValue(HealthBar.class);
        world.store(HealthBar.class).read(a, bar);
        assertThat(bar.width).isEqualTo(4.5f);

        injuries.victims(c);
        fight.tick(1);
        fight.tick(1);
        refresh.tick(1);
        assertThat(bars.refreshed().take()).containsExactly(c);
        refresh.tick(1);
        assertThat(bars.refreshed().take()).isEmpty();
    }

    @Test
    void changesBetweenTicksAreSeenByEveryObservingSystemOnItsNextRun() {
        var bars = injector.getInstance(HealthBars.class);
        var ward = injector.getInstance(Ward.class);
        var refresh = engine.systems(Refresh.class);
        var clinic = engine.systems(Clinic.class);
        var written = barred(10);
        var added = world.create();
        world.add(added, world.newValue(HealthBar.class));
        var stored = world.create();
        world.add(stored, world.newValue(HealthBar.class));
        refresh.tick(1);
        clinic.tick(1);
        bars.refreshed().take();
        ward.early().take();
        ward.late().take();

        write(written, 11);
        var health = world.newValue(Health.class);
        health.points = 12;
        world.add(added, health);
        health.points = 13;
        world.store(Health.class).add(stored, health);
        refresh.tick(1);
        clinic.tick(1);

        assertThat(bars.refreshed().take()).containsExactlyInAnyOrder(written, added, stored);
        assertThat(ward.early().take()).containsExactlyInAnyOrder(written, added, stored);
        assertThat(ward.late().take()).containsExactlyInAnyOrder(written, added, stored);
    }

    // Order: spawn, beforeFlush (the @Flush point), afterFlush, lateSpawn, last, reshaped, then the end-of-tick flush.
    @Test
    void addsAreSeenAfterEachFlushAndAnOverwriteStampsChangedOnly() {
        var arrivals = injector.getInstance(Arrivals.class);
        var arrive = engine.systems(Arrive.class);
        var overwritten = world.create();
        world.add(overwritten, world.newValue(Body.class));
        var early = world.create();
        var late = world.create();
        arrive.tick(1);
        assertThat(arrivals.afterFlushSeen().take()).as("first run").containsExactly(overwritten);
        arrivals.beforeFlushSeen().take();
        arrivals.lastSeen().take();
        arrivals.reshapedSeen().take();

        arrivals.early(early, overwritten);
        arrivals.late(late);
        arrive.tick(1);
        assertThat(arrivals.beforeFlushSeen().take()).isEmpty();
        assertThat(arrivals.afterFlushSeen().take()).containsExactly(early);
        assertThat(arrivals.lastSeen().take()).containsExactly(early);
        assertThat(arrivals.reshapedSeen().take()).containsExactlyInAnyOrder(overwritten, early);
        var body = world.newValue(Body.class);
        world.store(Body.class).read(overwritten, body);
        assertThat(body.radius).isEqualTo((float) overwritten);

        arrive.tick(1);
        assertThat(arrivals.beforeFlushSeen().take()).containsExactlyInAnyOrder(early, late);
        assertThat(arrivals.afterFlushSeen().take()).containsExactly(late);
        assertThat(arrivals.lastSeen().take()).containsExactly(late);
        assertThat(arrivals.reshapedSeen().take()).containsExactly(late);

        arrive.tick(1);
        assertThat(arrivals.beforeFlushSeen().take()).isEmpty();
        assertThat(arrivals.afterFlushSeen().take()).isEmpty();
        assertThat(arrivals.lastSeen().take()).isEmpty();
        assertThat(arrivals.reshapedSeen().take()).isEmpty();
    }

    @Test
    void addingATagSatisfiesAddedAndReAddingItStampsNothing() {
        var arrivals = injector.getInstance(Arrivals.class);
        var arrive = engine.systems(Arrive.class);
        var prey = world.create();
        arrive.tick(1);
        assertThat(arrivals.huntedSeen().take()).isEmpty();

        world.add(prey, Prey.class);
        arrive.tick(1);
        assertThat(arrivals.huntedSeen().take()).containsExactly(prey);

        world.add(prey, Prey.class);
        arrive.tick(1);
        assertThat(arrivals.huntedSeen().take()).isEmpty();
    }

    // `both` needs Health changed and Body added: the table of `stale` (Health, HealthBar and an old Body) is skipped
    // though its Health changed, while `fresh` gains its Body in a table of its own. `either` needs Health or HealthBar
    // changed.
    @Test
    void changeFiltersCombineWithAndAcrossAnnotationsAndOrWithinOne() {
        var combos = injector.getInstance(Combos.class);
        var combine = engine.systems(Combine.class);
        var stale = barred(1);
        world.add(stale, world.newValue(Body.class));
        var fresh = patient(2);
        var hurt = barred(3);
        var resized = barred(4);
        var untouched = barred(5);
        combine.tick(1);
        assertThat(combos.bothSeen().take()).as("first run").containsExactly(stale);
        assertThat(combos.eitherSeen().take())
                .as("first run")
                .containsExactlyInAnyOrder(stale, hurt, resized, untouched);

        write(stale, 10);
        world.add(fresh, world.newValue(Body.class));
        write(fresh, 20);
        write(hurt, 30);
        var bar = world.newValue(HealthBar.class);
        bar.width = 1;
        world.store(HealthBar.class).write(resized, bar);
        combine.tick(1);

        assertThat(combos.bothSeen().take()).containsExactly(fresh);
        assertThat(combos.eitherSeen().take()).containsExactlyInAnyOrder(stale, hurt, resized);
    }

    @Test
    void ownTicksReactivatedAndIntervalSystemsSeeEveryChangeSinceTheirLastStart() {
        var sentries = injector.getInstance(Sentries.class);
        var injuries = injector.getInstance(Injuries.class);
        var vigil = engine.systems(Vigil.class);
        var fight = engine.systems(Fight.class);
        var watch = engine.system(Sentries.class, "watch");
        var solo = engine.system(Sentries.class, "solo");
        var a = patient(10);
        var b = patient(20);
        var c = patient(30);

        vigil.tick(0.5f);
        solo.tick(0);
        assertThat(sentries.watched().take()).as("first run").containsExactly(a, b, c);
        assertThat(sentries.alone().take()).as("first run").containsExactly(a, b, c);
        assertThat(sentries.periodic().take()).as("not fired yet").isEmpty();
        vigil.tick(0.5f);
        assertThat(sentries.periodic().take()).as("first run").containsExactly(a, b, c);
        assertThat(sentries.watched().take()).isEmpty();

        watch.deactivate();
        injuries.victims(a);
        fight.tick(1);
        vigil.tick(0.5f);
        injuries.victims(b);
        fight.tick(1);
        vigil.tick(0.5f);
        assertThat(sentries.watched().take()).as("inactive").isEmpty();
        assertThat(sentries.periodic().take()).containsExactly(a, b);

        watch.activate();
        injuries.victims();
        vigil.tick(0.5f);
        assertThat(sentries.watched().take()).containsExactly(a, b);
        assertThat(sentries.periodic().take()).as("not fired").isEmpty();
        solo.tick(0);
        assertThat(sentries.alone().take()).containsExactly(a, b);

        injuries.victims(c);
        fight.tick(1);
        solo.tick(0);
        vigil.tick(0.5f);
        assertThat(sentries.alone().take()).containsExactly(c);
        assertThat(sentries.watched().take()).containsExactly(c);
        assertThat(sentries.periodic().take()).containsExactly(c);
    }

    @Test
    void anAddBetweenTicksAfterAFailedTickIsSeenOnceByTheSystemThatThrew() {
        var fragility = injector.getInstance(Fragility.class);
        var fragile = engine.systems(Fragile.class);
        var first = patient(1);
        fragility.armed(true);
        assertThatThrownBy(() -> fragile.tick(1)).hasMessage("added failed at " + first);
        fragility.armed(false);
        assertThat(fragility.addedSeen().take()).containsExactly(first);

        var later = world.create();
        world.add(later, world.newValue(Health.class));
        fragile.tick(1);
        assertThat(fragility.addedSeen().take()).containsExactly(later);
        fragile.tick(1);
        assertThat(fragility.addedSeen().take()).isEmpty();
    }

    @Test
    void aWriteBetweenTicksAfterAFailedTickIsSeenOnceByTheSystemThatThrew() {
        var fragility = injector.getInstance(Fragility.class);
        var brittle = engine.systems(Brittle.class);
        var first = placed(1);
        var second = placed(2);
        fragility.armed(true);
        assertThatThrownBy(() -> brittle.tick(1)).hasMessage("moved failed at " + first);
        fragility.armed(false);
        assertThat(fragility.movedSeen().take()).containsExactly(first);

        var position = world.newValue(Position.class);
        position.x(20);
        world.store(Position.class).write(second, position);
        brittle.tick(1);
        assertThat(fragility.movedSeen().take()).containsExactly(second);
        brittle.tick(1);
        assertThat(fragility.movedSeen().take()).isEmpty();
    }

    @Test
    void worldQueryPassesSeeEachChangeOnceAndNotWritesMadeDuringThem() {
        var a = patient(1);
        var b = patient(2);
        var c = patient(3);
        var d = patient(4);
        var hurt = world.query(Aspect.with().changed(Health.class));
        write(a, 10);
        assertThat(pass(hurt)).as("first pass").containsExactly(a);
        assertThat(pass(hurt)).isEmpty();

        write(c, 30);
        assertThat(hurt.count()).as("outside a pass").isOne();
        assertThat(hurt.contains(c)).isTrue();
        assertThat(hurt.contains(a)).isFalse();
        assertThat(pass(hurt)).containsExactly(c);

        write(a, 11);
        write(b, 21);
        var rows = new ArrayList<Long>();
        for (var cursor = hurt.cursor(); cursor.next(); ) {
            rows.add(cursor.entity());
            if (rows.size() == 1) {
                write(d, 40);
            }
            assertThat(hurt.count()).as("within the pass").isEqualTo(2);
            assertThat(hurt.contains(a)).isTrue();
            assertThat(hurt.contains(b)).isTrue();
            assertThat(hurt.contains(d)).as("written during the pass").isFalse();
        }
        assertThat(rows).containsExactly(a, b);
        assertThat(hurt.count()).as("outside a pass").isOne();
        assertThat(pass(hurt)).containsExactly(d);
        assertThat(pass(hurt)).isEmpty();
        assertThat(hurt.count()).isZero();
    }

    @Test
    void worldQueryAcceptsAChangedRequirementAndMatchesOnlyItsComponent() {
        var health = patient(1);
        var other = placed(2);
        var hurt = world.query(Aspect.with().changed(Health.class));
        write(health, 2);
        var position = world.newValue(Position.class);
        position.x(3);
        world.store(Position.class).write(other, position);

        assertThat(pass(hurt)).containsExactly(health);
    }

    @Test
    void aChangeFilteredQueryParameterAgreesWithinARunAndExcludesItsOwnWrites() {
        var survey = injector.getInstance(Survey.class);
        var surveying = engine.systems(Surveying.class);
        var a = placed(1);
        var b = placed(2);
        var c = placed(3);
        survey.probes(a, b, c);

        surveying.tick(1);
        var all = List.of(a, b, c);
        assertThat(survey.answers()).as("first run").containsExactly(new Answer(3, all, all), new Answer(3, all, all));

        var position = world.newValue(Position.class);
        position.x(10);
        world.store(Position.class).write(a, position);
        survey.writes(b);
        surveying.tick(1);
        var onlyA = List.of(a);
        assertThat(survey.answers()).containsExactly(new Answer(1, onlyA, onlyA), new Answer(1, onlyA, onlyA));

        survey.writes();
        surveying.tick(1);
        var none = new Answer(0, List.of(), List.of());
        assertThat(survey.answers()).containsExactly(none, none);
        world.store(Position.class).read(b, position);
        assertThat(position.x()).isEqualTo(3);
    }

    @Test
    void aHunterConsidersThePreyThatMovedSinceItsLastRun() {
        var hunt = engine.systems(Hunt.class);
        var hunter = placed(0);
        world.add(hunter, world.newValue(Hunter.class));
        var far = prey(10);
        var near = prey(3);
        hunt.tick(1);
        assertThat(hunter(hunter).prey).isEqualTo(near);

        var position = world.newValue(Position.class);
        position.x(1);
        world.store(Position.class).write(far, position);
        hunt.tick(1);
        assertThat(hunter(hunter).prey).isEqualTo(far);
        assertThat(hunter(hunter).distance).isEqualTo(1);
    }

    @Test
    void theBroadphaseInsertsAddedBodiesAndMovesChangedPositions() {
        var grid = injector.getInstance(SpatialGrid.class);
        var physics = engine.systems(Physics.class);
        var body = placed(1);
        world.add(body, world.newValue(Body.class));
        var later = placed(2);
        physics.tick(1);
        assertThat(grid.inserted()).containsExactly(body);
        assertThat(grid.moved()).as("first run").containsExactly(body);

        world.add(later, world.newValue(Body.class));
        physics.tick(1);
        assertThat(grid.inserted()).containsExactly(later);
        assertThat(grid.moved()).as("its position is unchanged").isEmpty();

        var position = world.newValue(Position.class);
        position.y(5);
        world.store(Position.class).write(body, position);
        physics.tick(1);
        assertThat(grid.inserted()).isEmpty();
        assertThat(grid.moved()).containsExactly(body);
    }

    @Test
    void providedValuesAreNeverStamped() {
        var vane = injector.getInstance(Weathervane.class);
        var breeze = engine.systems(Breeze.class);
        var a = patient(1);
        var b = patient(2);

        breeze.tick(1);
        assertThat(vane.felt().take()).as("first run").containsExactly(a, b);
        breeze.tick(1);
        breeze.tick(1);

        assertThat(vane.felt().take()).isEmpty();
        assertThat(vane.gust()).as("provided on every tick").isEqualTo(3);
        assertThat(vane.lastFelt()).as("received on the first run only").isEqualTo(1);
    }

    // Runs a pass of a world query and returns its entities.
    private static List<Long> pass(Query query) {
        var rows = new ArrayList<Long>();
        for (var cursor = query.cursor(); cursor.next(); ) {
            rows.add(cursor.entity());
        }
        return rows;
    }

    private long patient(int points) {
        var entity = world.create();
        var health = world.newValue(Health.class);
        health.points = points;
        world.add(entity, health);
        return entity;
    }

    private long barred(int points) {
        var entity = patient(points);
        world.add(entity, world.newValue(HealthBar.class));
        return entity;
    }

    private long placed(float x) {
        var entity = world.create();
        var position = world.newValue(Position.class);
        position.x(x);
        world.add(entity, position);
        return entity;
    }

    private long prey(float x) {
        var entity = placed(x);
        world.add(entity, Prey.class);
        return entity;
    }

    private long[] painted(int count) {
        var entities = new long[count];
        for (var i = 0; i < count; i++) {
            entities[i] = placed(0);
            world.add(entities[i], world.newValue(Meter.class));
        }
        return entities;
    }

    private void write(long entity, int points) {
        var health = world.newValue(Health.class);
        health.points = points;
        world.store(Health.class).write(entity, health);
    }

    private int points(long entity) {
        var health = world.newValue(Health.class);
        world.store(Health.class).read(entity, health);
        return health.points;
    }

    private Hunter hunter(long entity) {
        var hunter = world.newValue(Hunter.class);
        world.store(Hunter.class).read(entity, hunter);
        return hunter;
    }

    /// A hand-written position whose ordinate getter throws.
    private static final class BrokenPosition implements Position {
        @Override
        public float x() {
            return 5f;
        }

        @Override
        public void x(float x) {}

        @Override
        public float y() {
            throw new IllegalStateException("broken getter");
        }

        @Override
        public void y(float y) {}
    }
}
