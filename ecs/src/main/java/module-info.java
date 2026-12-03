import be.imgn.ecs.internal.$EngineImpl$$Factory;
import be.imgn.ecs.internal.$Wiring$$componentDescriptors$$Factory;
import be.imgn.ecs.internal.$Wiring$$engineConfig$$Factory;
import be.imgn.ecs.internal.$Wiring$$systemContributions$$Factory;
import be.imgn.ecs.internal.$WorldImpl$$Factory;

/// The imgn ecs runtime and its public API.
module be.imgn.ecs {
    requires be.imgn.gaia.core;
    requires be.imgn.inject;
    requires static transitive org.jspecify;

    exports be.imgn.ecs;
    exports be.imgn.ecs.spi;

    // The factories inject-processor generates for the runtime's beans, as listed in its compile-time note: on the
    // module path, inject finds factories through these provides directives only.
    provides be.imgn.inject.context.Factory with
            $EngineImpl$$Factory,
            $WorldImpl$$Factory,
            $Wiring$$componentDescriptors$$Factory,
            $Wiring$$engineConfig$$Factory,
            $Wiring$$systemContributions$$Factory;
}
