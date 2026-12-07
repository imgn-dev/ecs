package be.imgn.ecs.processor;

import be.imgn.ecs.processor.SystemParameter.ComponentParameter;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import org.jspecify.annotations.Nullable;

/// An observer method, checked: `@OnAdd`, `@OnRemove`, `@OnCreate` or `@OnDestroy`.
///
/// @param method the method
/// @param event the event it observes
/// @param observed the component it observes, for an addition or a removal; `null` for a creation or a destruction
/// @param parameters its parameters, in declared order
/// @param aspect its aspect: the observed component, the non-null component parameters, the aspect annotations and
/// the change filters of the method
record ObserverModel(
        ExecutableElement method,
        Event event,
        @Nullable TypeElement observed,
        List<SystemParameter> parameters,
        AspectModel aspect)
        implements MemberModel {

    /// Returns whether the observer sees removals, `@OnRemove` or `@OnDestroy`, whose values the engine captures
    /// before the entity loses them.
    boolean removal() {
        return event == Event.REMOVE || event == Event.DESTROY;
    }

    /// Returns the components a removal observer reads, whose values and stamps the engine captures: every
    /// component parameter, then every component of the change filters, without duplicates; none otherwise.
    List<TypeElement> captured() {
        if (!removal()) {
            return List.of();
        }
        return Stream.concat(
                        components().stream().map(ComponentParameter::component),
                        Stream.concat(aspect.changed().stream(), aspect.added().stream()))
                .distinct()
                .toList();
    }

    /// Returns whether the aspect is the engine's default for an observer: the observed component then every
    /// component parameter, none of them `@Nullable`, and no aspect annotation adding to it.
    boolean plainAspect() {
        var components = components();
        if (components.stream().anyMatch(ComponentParameter::nullable)
                || !aspect.none().isEmpty()
                || !aspect.any().isEmpty()) {
            return false;
        }
        var defaults = new ArrayList<TypeElement>();
        if (observed != null) {
            defaults.add(observed);
        }
        components.stream()
                .map(ComponentParameter::component)
                .filter(component -> !defaults.contains(component))
                .forEach(defaults::add);
        return aspect.all().equals(defaults);
    }

    /// The events an observer reacts to, each with its annotation.
    enum Event {
        ADD(Names.ON_ADD),
        REMOVE(Names.ON_REMOVE),
        CREATE(Names.ON_CREATE),
        DESTROY(Names.ON_DESTROY);

        private final String annotation;

        Event(String annotation) {
            this.annotation = annotation;
        }

        /// Returns the qualified name of the event's annotation.
        String annotation() {
            return annotation;
        }

        /// Returns the event's annotation as written, `@OnAdd`.
        String display() {
            return "@" + annotation.substring(annotation.lastIndexOf('.') + 1);
        }

        /// Returns whether the event is about one component, which the observer observes.
        boolean observesComponent() {
            return this == ADD || this == REMOVE;
        }
    }
}
