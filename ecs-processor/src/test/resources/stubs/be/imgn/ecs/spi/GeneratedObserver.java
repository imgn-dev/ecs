package be.imgn.ecs.spi;

public abstract class GeneratedObserver {
    private final ObserverInfo info;
    private final Object host;
    private boolean[] matches = new boolean[0];

    protected GeneratedObserver(ObserverInfo info, Object host) {
        this.info = info;
        this.host = host;
    }

    public final ObserverInfo info() {
        return info;
    }

    public final Object host() {
        return host;
    }

    public final void match(int tableId, boolean matched) {
        if (tableId >= matches.length) {
            matches = java.util.Arrays.copyOf(matches, tableId + 1);
        }
        matches[tableId] = matched;
    }

    protected final boolean[] matches() {
        return matches;
    }

    protected final int begin() {
        return 0;
    }

    protected final int since() {
        return 0;
    }

    protected final void end() {}

    public abstract void dispatch(EventBatch batch);
}
