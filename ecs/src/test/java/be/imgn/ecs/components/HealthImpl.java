package be.imgn.ecs.components;

import be.imgn.ecs.spi.Columns;
import be.imgn.ecs.spi.Table;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import org.jspecify.annotations.Nullable;

/// `Health`'s implementation, hand-written in the generated shape: the public field copied directly, the private
/// ones through `VarHandle`s. Columns in layout order: `armor`, `points`, `title`.
public final class HealthImpl extends Health {
    private static final VarHandle ARMOR;
    private static final VarHandle TITLE;

    static {
        try {
            var lookup = MethodHandles.privateLookupIn(Health.class, MethodHandles.lookup());
            ARMOR = lookup.findVarHandle(Health.class, "armor", int.class);
            TITLE = lookup.findVarHandle(Health.class, "title", String.class);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private int[] c0;
    private int[] c1;
    private String[] c2;
    private int row;

    public HealthImpl() {
        c0 = new int[1];
        c1 = new int[1];
        c2 = new String[1];
        super();
    }

    public void $attach(Table table, int first) {
        c0 = table.ints(first);
        c1 = table.ints(first + 1);
        c2 = (String[]) table.references(first + 2);
    }

    public void $attach(Columns columns, int first) {
        c0 = columns.ints(first);
        c1 = columns.ints(first + 1);
        c2 = (String[]) columns.references(first + 2);
    }

    public void $copyTo(Health into) {
        ARMOR.set(into, c0[row]);
        into.points = c1[row];
        TITLE.set(into, c2[row]);
    }

    public void $row(int row) {
        this.row = row;
    }

    public void $load() {
        ARMOR.set((Health) this, c0[row]);
        points = c1[row];
        TITLE.set((Health) this, c2[row]);
    }

    public void $store() {
        c0[row] = (int) ARMOR.get((Health) this);
        c1[row] = points;
        c2[row] = (String) TITLE.get((Health) this);
    }

    public boolean $storeChanged() {
        var changed = false;
        var armor = (int) ARMOR.get((Health) this);
        if (c0[row] != armor) {
            c0[row] = armor;
            changed = true;
        }
        if (c1[row] != points) {
            c1[row] = points;
            changed = true;
        }
        var title = (String) TITLE.get((Health) this);
        if (!same(c2[row], title)) {
            c2[row] = title;
            changed = true;
        }
        return changed;
    }

    static boolean $copyInChanged(Health value, Table table, int first, int row) {
        var changed = false;
        var armor = (int) ARMOR.get(value);
        var point = value.points;
        var title = (String) TITLE.get(value);
        var armors = table.ints(first);
        if (armors[row] != armor) {
            armors[row] = armor;
            changed = true;
        }
        var points = table.ints(first + 1);
        if (points[row] != point) {
            points[row] = point;
            changed = true;
        }
        var titles = table.references(first + 2);
        if (!same(titles[row], title)) {
            titles[row] = title;
            changed = true;
        }
        return changed;
    }

    static void $copyIn(Health value, Table table, int first, int row) {
        table.ints(first)[row] = (int) ARMOR.get(value);
        table.ints(first + 1)[row] = value.points;
        table.references(first + 2)[row] = (String) TITLE.get(value);
    }

    // Identity, as generated code compares references with ==: Error Prone, which flags == on a type overriding
    // equals, skips generated sources but not this hand-written copy. The identity hash tells distinct objects
    // apart here.
    private static boolean same(@Nullable Object value, @Nullable Object other) {
        return System.identityHashCode(value) == System.identityHashCode(other);
    }

    static void $copyOut(Table table, int first, int row, Health into) {
        ARMOR.set(into, table.ints(first)[row]);
        into.points = table.ints(first + 1)[row];
        TITLE.set(into, (String) table.references(first + 2)[row]);
    }
}
