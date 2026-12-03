package be.imgn.ecs.benchmarks.components;

import be.imgn.ecs.spi.Table;

/// The accessor baselines' `Wide`: the structure of the generated `$Wide$$Impl`, the column arrays attached
/// per table and the row placed per row.
public final class WideBaseline implements Wide {
    private float[] f00 = new float[1];
    private float[] f01 = new float[1];
    private float[] f02 = new float[1];
    private float[] f03 = new float[1];
    private float[] f04 = new float[1];
    private float[] f05 = new float[1];
    private float[] f06 = new float[1];
    private float[] f07 = new float[1];
    private float[] f08 = new float[1];
    private float[] f09 = new float[1];
    private float[] f10 = new float[1];
    private float[] f11 = new float[1];
    private float[] f12 = new float[1];
    private float[] f13 = new float[1];
    private float[] f14 = new float[1];
    private float[] f15 = new float[1];
    private int row;

    /// Creates a cursor with one-row columns of its own.
    public WideBaseline() {}

    /// Fetches the columns of a table.
    ///
    /// @param table the table
    /// @param first the component's first column in it
    public void attach(Table table, int first) {
        // One column after the other, in layout order: the generated `first + 9` is a magic number to Checkstyle.
        var column = first;
        f00 = table.floats(column++);
        f01 = table.floats(column++);
        f02 = table.floats(column++);
        f03 = table.floats(column++);
        f04 = table.floats(column++);
        f05 = table.floats(column++);
        f06 = table.floats(column++);
        f07 = table.floats(column++);
        f08 = table.floats(column++);
        f09 = table.floats(column++);
        f10 = table.floats(column++);
        f11 = table.floats(column++);
        f12 = table.floats(column++);
        f13 = table.floats(column++);
        f14 = table.floats(column++);
        f15 = table.floats(column++);
    }

    /// Places the cursor on a row.
    ///
    /// @param row the row
    public void row(int row) {
        this.row = row;
    }

    @Override
    public float f00() {
        return f00[row];
    }

    @Override
    public void f00(float f00) {
        this.f00[row] = f00;
    }

    @Override
    public float f01() {
        return f01[row];
    }

    @Override
    public void f01(float f01) {
        this.f01[row] = f01;
    }

    @Override
    public float f02() {
        return f02[row];
    }

    @Override
    public void f02(float f02) {
        this.f02[row] = f02;
    }

    @Override
    public float f03() {
        return f03[row];
    }

    @Override
    public void f03(float f03) {
        this.f03[row] = f03;
    }

    @Override
    public float f04() {
        return f04[row];
    }

    @Override
    public void f04(float f04) {
        this.f04[row] = f04;
    }

    @Override
    public float f05() {
        return f05[row];
    }

    @Override
    public void f05(float f05) {
        this.f05[row] = f05;
    }

    @Override
    public float f06() {
        return f06[row];
    }

    @Override
    public void f06(float f06) {
        this.f06[row] = f06;
    }

    @Override
    public float f07() {
        return f07[row];
    }

    @Override
    public void f07(float f07) {
        this.f07[row] = f07;
    }

    @Override
    public float f08() {
        return f08[row];
    }

    @Override
    public void f08(float f08) {
        this.f08[row] = f08;
    }

    @Override
    public float f09() {
        return f09[row];
    }

    @Override
    public void f09(float f09) {
        this.f09[row] = f09;
    }

    @Override
    public float f10() {
        return f10[row];
    }

    @Override
    public void f10(float f10) {
        this.f10[row] = f10;
    }

    @Override
    public float f11() {
        return f11[row];
    }

    @Override
    public void f11(float f11) {
        this.f11[row] = f11;
    }

    @Override
    public float f12() {
        return f12[row];
    }

    @Override
    public void f12(float f12) {
        this.f12[row] = f12;
    }

    @Override
    public float f13() {
        return f13[row];
    }

    @Override
    public void f13(float f13) {
        this.f13[row] = f13;
    }

    @Override
    public float f14() {
        return f14[row];
    }

    @Override
    public void f14(float f14) {
        this.f14[row] = f14;
    }

    @Override
    public float f15() {
        return f15[row];
    }

    @Override
    public void f15(float f15) {
        this.f15[row] = f15;
    }
}
