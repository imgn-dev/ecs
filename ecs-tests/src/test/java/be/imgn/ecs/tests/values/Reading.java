package be.imgn.ecs.tests.values;

import org.jspecify.annotations.Nullable;

/// Values of every primitive kind and two references, with how many times each half was set: what a consumer read on
/// its last run, or what a provider provides. Primitive fields, so recording allocates nothing.
public final class Reading {

    private boolean flag;
    private byte tiny;
    private short small;
    private char letter;
    private int count;
    private long big;
    private double ratio;
    private float alpha;
    private @Nullable Weather weather;
    private @Nullable Camera camera;
    private int numberRuns;
    private int otherRuns;

    /// Creates a reading of nothing.
    public Reading() {}

    /// Sets the numeric values and counts a run.
    ///
    /// @param tiny the `byte`
    /// @param small the `short`
    /// @param count the `int`
    /// @param big the `long`
    /// @param ratio the `double`
    public void numbers(byte tiny, short small, int count, long big, double ratio) {
        this.tiny = tiny;
        this.small = small;
        this.count = count;
        this.big = big;
        this.ratio = ratio;
        numberRuns++;
    }

    /// Sets the other values and counts a run.
    ///
    /// @param flag the `boolean`
    /// @param letter the `char`
    /// @param weather the weather
    public void others(boolean flag, char letter, @Nullable Weather weather) {
        this.flag = flag;
        this.letter = letter;
        this.weather = weather;
        otherRuns++;
    }

    /// Sets the `int` value alone.
    ///
    /// @param count the `int`
    public void countAlone(int count) {
        this.count = count;
    }

    /// Sets the weather alone.
    ///
    /// @param weather the weather
    public void weatherAlone(@Nullable Weather weather) {
        this.weather = weather;
    }

    /// Sets the render alpha and the camera.
    ///
    /// @param alpha the render alpha
    /// @param camera the camera
    public void view(float alpha, @Nullable Camera camera) {
        this.alpha = alpha;
        this.camera = camera;
    }

    /// Returns the `boolean` value.
    ///
    /// @return the value
    public boolean flag() {
        return flag;
    }

    /// Returns the `byte` value.
    ///
    /// @return the value
    public byte tiny() {
        return tiny;
    }

    /// Returns the `short` value.
    ///
    /// @return the value
    public short small() {
        return small;
    }

    /// Returns the `char` value.
    ///
    /// @return the value
    public char letter() {
        return letter;
    }

    /// Returns the `int` value.
    ///
    /// @return the value
    public int count() {
        return count;
    }

    /// Returns the `long` value.
    ///
    /// @return the value
    public long big() {
        return big;
    }

    /// Returns the `double` value.
    ///
    /// @return the value
    public double ratio() {
        return ratio;
    }

    /// Returns the render alpha.
    ///
    /// @return the value
    public float alpha() {
        return alpha;
    }

    /// Returns the weather.
    ///
    /// @return the weather, or `null`
    public @Nullable Weather weather() {
        return weather;
    }

    /// Returns the camera.
    ///
    /// @return the camera, or `null`
    public @Nullable Camera camera() {
        return camera;
    }

    /// Returns how many times the numeric values were set.
    ///
    /// @return the count
    public int numberRuns() {
        return numberRuns;
    }

    /// Returns how many times the other values were set.
    ///
    /// @return the count
    public int otherRuns() {
        return otherRuns;
    }
}
