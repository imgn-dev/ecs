package be.imgn.ecs.benchmarks.spike;

/**
 * The generated cursor of {@code Wide} for tables where it is tracked: a setter stamps the row when the bits change.
 */
final class StampingWideCursor implements WideView {
    private float[] f0 = new float[0];
    private float[] f1 = new float[0];
    private float[] f2 = new float[0];
    private float[] f3 = new float[0];
    private float[] f4 = new float[0];
    private float[] f5 = new float[0];
    private float[] f6 = new float[0];
    private float[] f7 = new float[0];
    private float[] f8 = new float[0];
    private float[] f9 = new float[0];
    private float[] f10 = new float[0];
    private float[] f11 = new float[0];
    private float[] f12 = new float[0];
    private float[] f13 = new float[0];
    private float[] f14 = new float[0];
    private float[] f15 = new float[0];
    private int[] changed = new int[0];
    private int stamp;
    private boolean touched;
    private int row;

    void attach(
            float[] f0,
            float[] f1,
            float[] f2,
            float[] f3,
            float[] f4,
            float[] f5,
            float[] f6,
            float[] f7,
            float[] f8,
            float[] f9,
            float[] f10,
            float[] f11,
            float[] f12,
            float[] f13,
            float[] f14,
            float[] f15,
            int[] changed,
            int stamp) {
        this.f0 = f0;
        this.f1 = f1;
        this.f2 = f2;
        this.f3 = f3;
        this.f4 = f4;
        this.f5 = f5;
        this.f6 = f6;
        this.f7 = f7;
        this.f8 = f8;
        this.f9 = f9;
        this.f10 = f10;
        this.f11 = f11;
        this.f12 = f12;
        this.f13 = f13;
        this.f14 = f14;
        this.f15 = f15;
        this.changed = changed;
        this.stamp = stamp;
        this.touched = false;
    }

    void row(int row) {
        this.row = row;
    }

    /** Whether a row was stamped since {@link #attach}. */
    boolean touched() {
        return touched;
    }

    @Override
    public float f0() {
        return f0[row];
    }

    @Override
    public void f0(float f0) {
        if (Float.floatToRawIntBits(f0) != Float.floatToRawIntBits(this.f0[row])) {
            this.f0[row] = f0;
            changed[row] = stamp;
            touched = true;
        }
    }

    @Override
    public float f1() {
        return f1[row];
    }

    @Override
    public void f1(float f1) {
        if (Float.floatToRawIntBits(f1) != Float.floatToRawIntBits(this.f1[row])) {
            this.f1[row] = f1;
            changed[row] = stamp;
            touched = true;
        }
    }

    @Override
    public float f2() {
        return f2[row];
    }

    @Override
    public void f2(float f2) {
        if (Float.floatToRawIntBits(f2) != Float.floatToRawIntBits(this.f2[row])) {
            this.f2[row] = f2;
            changed[row] = stamp;
            touched = true;
        }
    }

    @Override
    public float f3() {
        return f3[row];
    }

    @Override
    public void f3(float f3) {
        if (Float.floatToRawIntBits(f3) != Float.floatToRawIntBits(this.f3[row])) {
            this.f3[row] = f3;
            changed[row] = stamp;
            touched = true;
        }
    }

    @Override
    public float f4() {
        return f4[row];
    }

    @Override
    public void f4(float f4) {
        if (Float.floatToRawIntBits(f4) != Float.floatToRawIntBits(this.f4[row])) {
            this.f4[row] = f4;
            changed[row] = stamp;
            touched = true;
        }
    }

    @Override
    public float f5() {
        return f5[row];
    }

    @Override
    public void f5(float f5) {
        if (Float.floatToRawIntBits(f5) != Float.floatToRawIntBits(this.f5[row])) {
            this.f5[row] = f5;
            changed[row] = stamp;
            touched = true;
        }
    }

    @Override
    public float f6() {
        return f6[row];
    }

    @Override
    public void f6(float f6) {
        if (Float.floatToRawIntBits(f6) != Float.floatToRawIntBits(this.f6[row])) {
            this.f6[row] = f6;
            changed[row] = stamp;
            touched = true;
        }
    }

    @Override
    public float f7() {
        return f7[row];
    }

    @Override
    public void f7(float f7) {
        if (Float.floatToRawIntBits(f7) != Float.floatToRawIntBits(this.f7[row])) {
            this.f7[row] = f7;
            changed[row] = stamp;
            touched = true;
        }
    }

    @Override
    public float f8() {
        return f8[row];
    }

    @Override
    public void f8(float f8) {
        if (Float.floatToRawIntBits(f8) != Float.floatToRawIntBits(this.f8[row])) {
            this.f8[row] = f8;
            changed[row] = stamp;
            touched = true;
        }
    }

    @Override
    public float f9() {
        return f9[row];
    }

    @Override
    public void f9(float f9) {
        if (Float.floatToRawIntBits(f9) != Float.floatToRawIntBits(this.f9[row])) {
            this.f9[row] = f9;
            changed[row] = stamp;
            touched = true;
        }
    }

    @Override
    public float f10() {
        return f10[row];
    }

    @Override
    public void f10(float f10) {
        if (Float.floatToRawIntBits(f10) != Float.floatToRawIntBits(this.f10[row])) {
            this.f10[row] = f10;
            changed[row] = stamp;
            touched = true;
        }
    }

    @Override
    public float f11() {
        return f11[row];
    }

    @Override
    public void f11(float f11) {
        if (Float.floatToRawIntBits(f11) != Float.floatToRawIntBits(this.f11[row])) {
            this.f11[row] = f11;
            changed[row] = stamp;
            touched = true;
        }
    }

    @Override
    public float f12() {
        return f12[row];
    }

    @Override
    public void f12(float f12) {
        if (Float.floatToRawIntBits(f12) != Float.floatToRawIntBits(this.f12[row])) {
            this.f12[row] = f12;
            changed[row] = stamp;
            touched = true;
        }
    }

    @Override
    public float f13() {
        return f13[row];
    }

    @Override
    public void f13(float f13) {
        if (Float.floatToRawIntBits(f13) != Float.floatToRawIntBits(this.f13[row])) {
            this.f13[row] = f13;
            changed[row] = stamp;
            touched = true;
        }
    }

    @Override
    public float f14() {
        return f14[row];
    }

    @Override
    public void f14(float f14) {
        if (Float.floatToRawIntBits(f14) != Float.floatToRawIntBits(this.f14[row])) {
            this.f14[row] = f14;
            changed[row] = stamp;
            touched = true;
        }
    }

    @Override
    public float f15() {
        return f15[row];
    }

    @Override
    public void f15(float f15) {
        if (Float.floatToRawIntBits(f15) != Float.floatToRawIntBits(this.f15[row])) {
            this.f15[row] = f15;
            changed[row] = stamp;
            touched = true;
        }
    }
}
