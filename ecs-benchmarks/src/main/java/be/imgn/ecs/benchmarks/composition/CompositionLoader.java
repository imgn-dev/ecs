package be.imgn.ecs.benchmarks.composition;

import be.imgn.inject.context.Factory;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;

/// A class loader that loads every class through its parent but lists as inject factories only those of the runtime
/// and of the composition hosts and the benchmarks' components, so an injector created with it as context class loader
/// builds their engine rather
/// than the whole module's (inject finds factories with `ServiceLoader` through the context class loader).
final class CompositionLoader extends ClassLoader {
    private static final String FACTORIES = "META-INF/services/" + Factory.class.getName();
    private static final String BENCHMARKS = "be.imgn.ecs.benchmarks.";
    private static final String FIXTURE = CompositionLoader.class.getPackageName() + ".";
    private static final String COMPONENTS = "be.imgn.ecs.benchmarks.components.";

    private final URL factories;

    CompositionLoader(ClassLoader parent) throws IOException {
        super(parent);
        var kept = new StringBuilder();
        for (var url : Collections.list(parent.getResources(FACTORIES))) {
            try (var reader = new BufferedReader(new InputStreamReader(url.openStream(), StandardCharsets.UTF_8))) {
                reader.lines()
                        .map(String::strip)
                        .filter(line ->
                                !line.startsWith(BENCHMARKS) || line.startsWith(FIXTURE) || line.startsWith(COMPONENTS))
                        .forEach(line -> kept.append(line).append('\n'));
            }
        }
        factories = inMemory(kept.toString().getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public Enumeration<URL> getResources(String name) throws IOException {
        return name.equals(FACTORIES) ? Collections.enumeration(List.of(factories)) : super.getResources(name);
    }

    private static URL inMemory(byte[] content) throws IOException {
        return URL.of(URI.create("memory:/" + FACTORIES), new URLStreamHandler() {
            @Override
            protected URLConnection openConnection(URL url) {
                return new URLConnection(url) {
                    @Override
                    public void connect() {}

                    @Override
                    public InputStream getInputStream() {
                        return new ByteArrayInputStream(content);
                    }
                };
            }
        });
    }
}
