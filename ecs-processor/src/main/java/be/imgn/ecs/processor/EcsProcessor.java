package be.imgn.ecs.processor;

import be.imgn.gaia.processing.ProcessingContext;
import be.imgn.gaia.processing.Step;
import be.imgn.gaia.processing.StepProcessor;
import java.util.LinkedHashMap;
import java.util.List;

/// The annotation processor of imgn ecs. For each `@Component` type it generates `$C$$Impl`, the component's
/// implementation over the storage columns, `$C$$Component`, its descriptor, and `$C$$Store`, its store, a
/// `RelationStore` for a `@Relation` component; for each phase annotation (an annotation marked `@PhaseAnnotation`),
/// its descriptor `$P$$Phase`; for each value annotation (an annotation marked `@ValueAnnotation`), its descriptor
/// `$V$$Value`, which owns the value's slot; for each class with systems, the methods annotated with a group
/// annotation (an annotation marked `@GroupingAnnotation`), a phase annotation or `@Standalone`, one
/// `$Host$$method$$System` per system; for each class with observers, the methods annotated `@OnAdd`, `@OnRemove`,
/// `@OnCreate` or `@OnDestroy`, one `$Host$$method$$Observer` per observer; and for each of these classes the
/// contribution `$Host$$Systems`, which inject adds to the engine. It checks what it processes, the ordering cycles of
/// the compilation included, and reports each problem on the element at fault. Like inject's processor, it claims no
/// annotation.
///
/// @since 0.1.0
public final class EcsProcessor extends StepProcessor {

    /// Creates the processor; javac does, through the service loader.
    ///
    /// @since 0.1.0
    public EcsProcessor() {}

    @Override
    protected Iterable<? extends Step> steps(ProcessingContext context) {
        var components = new Components();
        var ordering = new Ordering();
        var values = new ValueRegistry();
        return List.of(
                new ComponentStep(context, components),
                new ReferenceStep(context),
                new RetentionStep(context),
                new PhaseStep(context, ordering),
                new ValueStep(context, values),
                new ValuePlacementStep(context),
                new HostStep(context, components, new LinkedHashMap<>(), ordering, values),
                new LocalComponentStep(context));
    }
}
