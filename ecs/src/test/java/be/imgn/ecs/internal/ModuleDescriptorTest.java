package be.imgn.ecs.internal;

import static org.assertj.core.api.Assertions.assertThat;

import be.imgn.inject.context.Factory;
import java.lang.module.ModuleDescriptor;
import org.junit.jupiter.api.Test;

/// The runtime's unit tests run on the module path, where inject finds factories only through `provides`.
class ModuleDescriptorTest {

    @Test
    void providesTheGeneratedFactories() throws ClassNotFoundException {
        var descriptor = WorldImpl.class.getModule().getDescriptor();
        assertThat(descriptor).isNotNull();

        var provided = descriptor.provides().stream()
                .filter(provides -> provides.service().equals(Factory.class.getName()))
                .flatMap(provides -> provides.providers().stream())
                .toList();

        assertThat(provided)
                .containsExactlyInAnyOrder(
                        "be.imgn.ecs.internal.$EngineImpl$$Factory",
                        "be.imgn.ecs.$$0PreUpdate$0$0Phase$$Factory",
                        "be.imgn.ecs.$$0PostUpdate$0$0Phase$$Factory",
                        "be.imgn.ecs.$$0PreRender$0$0Phase$$Factory",
                        "be.imgn.ecs.$$0PostRender$0$0Phase$$Factory",
                        "be.imgn.ecs.$$0ChildOf$0$0Component$$Factory",
                        "be.imgn.ecs.internal.$WorldImpl$$Factory",
                        "be.imgn.ecs.internal.$Wiring$$componentDescriptors$$Factory",
                        "be.imgn.ecs.internal.$Wiring$$engineConfig$$Factory",
                        "be.imgn.ecs.internal.$Wiring$$systemContributions$$Factory",
                        "be.imgn.ecs.internal.$Wiring$$valueDescriptors$$Factory");
        for (var name : provided) {
            assertThat(Factory.class).isAssignableFrom(Class.forName(name));
        }
        assertThat(descriptor.exports())
                .extracting(ModuleDescriptor.Exports::source)
                .containsExactlyInAnyOrder("be.imgn.ecs", "be.imgn.ecs.spi");
    }
}
