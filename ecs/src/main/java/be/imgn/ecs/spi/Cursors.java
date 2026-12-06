package be.imgn.ecs.spi;

import be.imgn.ecs.Cursor;
import be.imgn.ecs.internal.ApiAccess;

/// The position of a [Cursor], for generated stores reading the row it is on; engine-only.
///
/// @since 0.1.0
public final class Cursors {

    private static final ApiAccess.CursorAccess ACCESS = ApiAccess.cursors();

    private Cursors() {}

    /// Returns the table of the row a cursor is on.
    ///
    /// @param cursor the cursor
    /// @return its table
    /// @throws NullPointerException if `cursor` is `null`
    /// @throws IllegalStateException if the cursor is not on a row
    /// @since 0.1.0
    public static Table table(Cursor cursor) {
        return ACCESS.table(cursor);
    }

    /// Returns the column holder of the table a cursor is in, the table's current one.
    ///
    /// @param cursor the cursor
    /// @return the holder
    /// @throws NullPointerException if `cursor` is `null`
    /// @throws IllegalStateException if the cursor is not on a row
    /// @since 0.1.0
    public static Columns columns(Cursor cursor) {
        return ACCESS.columns(cursor);
    }

    /// Returns the row a cursor is on, unchecked: call it after [#columns(Cursor)], which checks.
    ///
    /// @param cursor the cursor
    /// @return its row
    /// @throws NullPointerException if `cursor` is `null`
    /// @since 0.1.0
    public static int row(Cursor cursor) {
        return ACCESS.row(cursor);
    }
}
