package be.imgn.ecs.processor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import javax.lang.model.element.TypeElement;

/// The value annotations of this compilation that have errors, and the providers of the hosts generated so far, across
/// rounds: so that a host reports nothing more on a value already reported, and the providers of one value in several
/// hosts are found once the rounds are over.
final class ValueRegistry {

    private final Set<String> invalid = new HashSet<>();
    private final Map<String, List<Provider>> providers = new TreeMap<>();

    /// Records a value annotation of this compilation that has errors.
    void invalid(TypeElement annotation) {
        invalid.add(annotation.getQualifiedName().toString());
    }

    /// Returns whether a value annotation of this compilation has errors, already reported.
    boolean isInvalid(TypeElement annotation) {
        return invalid.contains(annotation.getQualifiedName().toString());
    }

    /// Records a provider of a value.
    ///
    /// @param value the value's binary name
    /// @param provider the provider
    void provider(String value, Provider provider) {
        providers.computeIfAbsent(value, key -> new ArrayList<>()).add(provider);
    }

    /// Returns the unconditional providers of each value with more than one in different hosts, by value binary name,
    /// each list in (host binary name, declaration index) order.
    Map<String, List<Provider>> conflicts() {
        var conflicts = new TreeMap<String, List<Provider>>();
        providers.forEach((value, all) -> {
            var unconditional = all.stream()
                    .filter(provider -> !provider.conditional())
                    .sorted(Comparator.comparing(Provider::host).thenComparingInt(Provider::index))
                    .toList();
            if (unconditional.stream().map(Provider::host).distinct().count() > 1) {
                conflicts.put(value, unconditional);
            }
        });
        return conflicts;
    }

    /// A provider of a value.
    ///
    /// @param host the binary name of its host
    /// @param qualifiedHost the qualified name of its host, to find it again
    /// @param index its declaration index among the host's systems
    /// @param method its name
    /// @param conditional whether its host carries an inject condition, so that it may be left out of an engine
    record Provider(String host, String qualifiedHost, int index, String method, boolean conditional) {

        /// Returns the provider as named in messages, `a.B.method`.
        String display() {
            return host + "." + method;
        }
    }
}
