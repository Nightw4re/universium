package com.universium.astraporta.core.geometry;

/** The three planes a gate can stand in: u runs across the opening, v up it, w along its normal. */
public enum Plane {
    XY, XZ, YZ;

    public Pos at(int u, int v, int w) {
        return switch (this) {
            case XY -> new Pos(u, v, w);
            case XZ -> new Pos(u, w, v);
            case YZ -> new Pos(w, v, u);
        };
    }

    public int u(Pos pos) {
        return this == YZ ? pos.z() : pos.x();
    }

    public int v(Pos pos) {
        return this == XZ ? pos.z() : pos.y();
    }

    public int w(Pos pos) {
        return switch (this) {
            case XY -> pos.z();
            case XZ -> pos.y();
            case YZ -> pos.x();
        };
    }

    public double u(Vec vec) {
        return this == YZ ? vec.z() : vec.x();
    }

    public double v(Vec vec) {
        return this == XZ ? vec.z() : vec.y();
    }

    public double w(Vec vec) {
        return switch (this) {
            case XY -> vec.z();
            case XZ -> vec.y();
            case YZ -> vec.x();
        };
    }

    public Vec vec(double u, double v, double w) {
        return switch (this) {
            case XY -> new Vec(u, v, w);
            case XZ -> new Vec(u, w, v);
            case YZ -> new Vec(w, v, u);
        };
    }

    public boolean vertical() {
        return this != XZ;
    }
}
