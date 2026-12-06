package be.imgn.ecs.spi;

import java.util.List;

public final class SystemInfo extends MemberInfo {
    private final String group;
    private final boolean flush;
    private final List<String> components;
    private final List<String> all;
    private final List<String> none;
    private final List<String> any;

    public SystemInfo(String host, String method, int declarationIndex, String group, String... components) {
        this(host, method, declarationIndex, group, false, components);
    }

    public SystemInfo(
            String host, String method, int declarationIndex, String group, boolean flush, String... components) {
        this(host, method, declarationIndex, group, flush, components, components, new String[0], new String[0]);
    }

    public SystemInfo(
            String host,
            String method,
            int declarationIndex,
            String group,
            boolean flush,
            String[] components,
            String[] all,
            String[] none,
            String[] any) {
        super(host, method, declarationIndex);
        this.group = group;
        this.flush = flush;
        this.components = List.of(components);
        this.all = List.of(all);
        this.none = List.of(none);
        this.any = List.of(any);
    }

    public String group() {
        return group;
    }

    public boolean flush() {
        return flush;
    }

    public List<String> components() {
        return components;
    }

    public List<String> all() {
        return all;
    }

    public List<String> none() {
        return none;
    }

    public List<String> any() {
        return any;
    }
}
