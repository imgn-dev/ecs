import be.imgn.ecs.$$0ChildOf$0$0Component$$Factory;
import be.imgn.ecs.$$0PostRender$0$0Phase$$Factory;
import be.imgn.ecs.$$0PostUpdate$0$0Phase$$Factory;
import be.imgn.ecs.$$0PreRender$0$0Phase$$Factory;
import be.imgn.ecs.$$0PreUpdate$0$0Phase$$Factory;
import be.imgn.ecs.internal.$EngineImpl$$Factory;
import be.imgn.ecs.internal.$Wiring$$componentDescriptors$$Factory;
import be.imgn.ecs.internal.$Wiring$$engineConfig$$Factory;
import be.imgn.ecs.internal.$Wiring$$systemContributions$$Factory;
import be.imgn.ecs.internal.$Wiring$$valueDescriptors$$Factory;
import be.imgn.ecs.internal.$WorldImpl$$Factory;

/// The imgn ecs runtime and its public API.
module be.imgn.ecs {
    // Transitive: the generated phase descriptors and their factories in the exported package use inject's types, as
    // the contributions and factories generated in user modules do.
    requires transitive be.imgn.inject;
    requires be.imgn.gaia.core;
    requires static transitive org.jspecify;

    exports be.imgn.ecs;
    exports be.imgn.ecs.spi;

    // The factories inject-processor generates for the runtime's beans, the shipped phase descriptors and ChildOf's
    // descriptor, as listed in its compile-time note: on the module path, inject finds factories through these provides
    // directives only.
    provides be.imgn.inject.context.Factory with
            $EngineImpl$$Factory,
            $WorldImpl$$Factory,
            $Wiring$$componentDescriptors$$Factory,
            $Wiring$$engineConfig$$Factory,
            $Wiring$$systemContributions$$Factory,
            $Wiring$$valueDescriptors$$Factory,
            $$0PostRender$0$0Phase$$Factory,
            $$0PostUpdate$0$0Phase$$Factory,
            $$0PreRender$0$0Phase$$Factory,
            $$0PreUpdate$0$0Phase$$Factory,
            $$0ChildOf$0$0Component$$Factory;
}
