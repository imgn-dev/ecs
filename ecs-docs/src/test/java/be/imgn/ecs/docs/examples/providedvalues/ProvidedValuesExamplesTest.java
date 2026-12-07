package be.imgn.ecs.docs.examples.providedvalues;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import be.imgn.ecs.Engine;
import be.imgn.ecs.World;
import be.imgn.inject.Injector;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class ProvidedValuesExamplesTest {

    private final Injector injector = Injector.create();
    private final Engine engine = injector.getInstance(Engine.class);
    private final World world = engine.world();

    @AfterEach
    void close() {
        injector.close();
    }

    @Test
    void theProviderRunsBeforeItsConsumersInTheSameTick() {
        long entity = sprite(10, 0);

        engine.systems(Frame.class).tick(1f / 120);

        var sprite = world.newValue(Sprite.class);
        world.store(Sprite.class).read(entity, sprite);
        assertThat(sprite.x()).isCloseTo(5, within(0.001f));
    }

    @Test
    void aNullableConsumerReadsNullUntilACameraIsProvided() {
        long entity = sprite(10, 10);
        var frame = engine.systems(Frame.class);
        var sprite = world.newValue(Sprite.class);

        frame.tick(1f / 120);
        world.store(Sprite.class).read(entity, sprite);
        assertThat(sprite.visible()).isFalse();

        engine.system(Cameras.class, "active").bean().follow(new Camera(8, 5));
        frame.tick(1f / 120);
        world.store(Sprite.class).read(entity, sprite);
        assertThat(sprite.visible()).isTrue();
    }

    private long sprite(float x, float previousX) {
        long entity = world.create();
        var position = world.newValue(Position.class);
        position.x(x);
        world.add(entity, position);
        var previous = world.newValue(Previous.class);
        previous.x(previousX);
        world.add(entity, previous);
        world.add(entity, world.newValue(Sprite.class));
        return entity;
    }
}
