package be.imgn.ecs.internal;

import be.imgn.ecs.spi.ComponentDescriptor;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.jspecify.annotations.Nullable;

/// The components of one world: ids by binary name (0 to n − 1, so they do not depend on the order of the
/// descriptor set) and the resolution of runtime classes to components.
final class ComponentRegistry {

    private final ComponentType[] types;
    private final ComponentDescriptor[] descriptors;
    private final Map<String, ComponentType> byName = new HashMap<>();
    private final Map<Class<?>, ComponentType> byClass = new HashMap<>();
    private final ClassValue<ClassResolution> resolutions = new ClassValue<>() {
        @Override
        protected ClassResolution computeValue(Class<?> type) {
            return resolveUncached(type);
        }
    };

    /// Registers the components, creating each one's default instance with `newValue()`, once.
    ///
    /// @throws IllegalArgumentException if two descriptors describe the same component
    ComponentRegistry(Collection<ComponentDescriptor> components) {
        descriptors = components.stream()
                .sorted(Comparator.comparing(descriptor -> descriptor.type().getName()))
                .toArray(ComponentDescriptor[]::new);
        types = new ComponentType[descriptors.length];
        for (var id = 0; id < descriptors.length; id++) {
            var descriptor = descriptors[id];
            var type = new ComponentType(id, descriptor, descriptor.newValue());
            if (byName.putIfAbsent(descriptor.type().getName(), type) != null) {
                throw new IllegalArgumentException(
                        "Two descriptors for component " + descriptor.type().getName());
            }
            byClass.put(descriptor.type(), type);
            types[id] = type;
        }
    }

    /// Returns the number of components.
    int size() {
        return types.length;
    }

    /// Returns the descriptors indexed by id; the caller must not modify the array.
    ComponentDescriptor[] descriptors() {
        return descriptors;
    }

    /// Returns a component by id.
    ComponentType type(int id) {
        return types[id];
    }

    /// Returns a component's id by its binary name, or `-1` if the world has no descriptor for it.
    int id(String binaryName) {
        var type = byName.get(binaryName);
        return type == null ? -1 : type.id();
    }

    /// Resolves a runtime class to its component; computed once per class, allocation-free afterwards.
    ClassResolution resolve(Class<?> type) {
        return resolutions.get(type);
    }

    // Walks the class, its superclass chain and every superinterface, each once. A component never extends another,
    // so two hits are always two components.
    private ClassResolution resolveUncached(Class<?> type) {
        var hits = new TreeSet<String>();
        @Nullable ComponentType hit = null;
        var seen = new HashSet<Class<?>>();
        var pending = new ArrayDeque<Class<?>>();
        pending.add(type);
        while (!pending.isEmpty()) {
            var current = pending.remove();
            if (!seen.add(current)) {
                continue;
            }
            var component = byClass.get(current);
            if (component != null) {
                hit = component;
                hits.add(current.getName());
            }
            var superclass = current.getSuperclass();
            if (superclass != null) {
                pending.add(superclass);
            }
            pending.addAll(List.of(current.getInterfaces()));
        }
        if (hit == null) {
            return NotAComponent.INSTANCE;
        }
        return hits.size() == 1 ? hit : new AmbiguousComponent(List.copyOf(hits));
    }
}
