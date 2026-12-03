import be.imgn.ecs.processor.EcsProcessor;
import javax.annotation.processing.Processor;

/// The imgn ecs annotation processor.
module be.imgn.ecs.processor {
    requires java.compiler;
    requires jdk.compiler;
    requires be.imgn.gaia.processing;
    requires static org.jspecify;

    provides Processor with
            EcsProcessor;
}
