package be.imgn.ecs.docs.examples.aspectsandqueries;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.ecs.Aspect;
import be.imgn.ecs.Engine;
import be.imgn.ecs.EngineConfig;
import be.imgn.ecs.World;
import be.imgn.inject.Injector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class AspectsAndQueriesExamplesTest {

    private final Injector injector = Injector.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void aspectsAndOptionalComponentsSelectTheEntities() {
        long open = body(10, 0, false);
        long frozenInsulated = body(10, 0.5f, true);
        long insulated = body(10, 0.5f, false);

        engine.systems(Climate.class).tick(1);

        assertThat(degrees(open)).isEqualTo(9);
        assertThat(degrees(frozenInsulated)).isEqualTo(9);
        assertThat(degrees(insulated)).isEqualTo(10);
    }

    @Test
    void anAspectAnnotationGathersItsComponents() {
        foe(Enemy.class, false);
        foe(Boss.class, true);
        foe(Boss.class, false);
        world.add(world.create(), Position.class);

        engine.systems(Climate.class).tick(1);

        assertThat(engine.system(Alarms.class, "raise").bean().raised()).isEqualTo(2);
    }

    @Test
    void aQueryParameterIteratesAnotherSet() {
        long body = body(0, 0, false);
        world.add(body, Position.class);
        fireAt(1, 1);
        fireAt(5, 5);

        engine.systems(Heat.class).tick(1);

        assertThat(degrees(body)).isEqualTo(5);
    }

    @Test
    void worldQueriesCountTestAndIterate() {
        long frozenBody = body(10, 0, true);
        body(20, 0, false);

        var frozen = world.query(Aspect.with(Frozen.class, Temperature.class));
        var temperature = world.newValue(Temperature.class);
        var temperatures = world.store(Temperature.class);
        float total = 0;
        try (var cursor = frozen.cursor()) {
            while (cursor.next()) {
                temperatures.read(cursor, temperature);
                total += temperature.degrees();
            }
        }

        int count = frozen.count();
        boolean held = frozen.contains(frozenBody);
        assertThat(total).isEqualTo(10);
        assertThat(count).isOne();
        assertThat(held).isTrue();
        var targets =
                world.query(Aspect.with(Position.class).without(Frozen.class).withAny(Enemy.class, Boss.class));
        assertThat(targets.count()).isZero();
    }

    @Test
    void theCursorPoolDepthIsConfigured() {
        var injector = Injector.builder()
                .bind(EngineConfig.class, EngineConfig.defaults().cursorPoolDepth(8))
                .build();
        try (injector) {
            var world = injector.getInstance(World.class);
            var all = world.query(Aspect.with(Temperature.class));
            assertThat(all.count()).isZero();
        }
    }

    private long body(float degrees, float insulation, boolean frozen) {
        long body = world.create();
        var temperature = world.newValue(Temperature.class);
        temperature.degrees(degrees);
        world.add(body, temperature);
        if (insulation > 0) {
            var value = world.newValue(Insulation.class);
            value.factor(insulation);
            world.add(body, value);
        }
        if (frozen) {
            world.add(body, Frozen.class);
        }
        return body;
    }

    private void foe(Class<?> kind, boolean frozen) {
        long foe = world.create();
        world.add(foe, Position.class);
        world.add(foe, kind);
        if (frozen) {
            world.add(foe, Frozen.class);
        }
    }

    private void fireAt(float x, float y) {
        long fire = world.create();
        var position = world.newValue(Position.class);
        position.x(x);
        position.y(y);
        world.add(fire, position);
        world.add(fire, Burning.class);
    }

    private float degrees(long entity) {
        var temperature = world.newValue(Temperature.class);
        world.store(Temperature.class).read(entity, temperature);
        return temperature.degrees();
    }
}
