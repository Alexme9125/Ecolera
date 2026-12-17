package com.ecolera.ecera.fusion;

import com.ecolera.ecera.common.fusion.FusionKind;

import net.minecraft.world.phys.Vec3;

/** Client-side optical paths. Only the core's phase needs to be sent by the server. */
final class FusionEffects {
    private static final double TAU = 2 * Math.PI;
    private static final int ICE = 0xffe9ffff,
            CYAN = 0xff24eaff,
            LILAC = 0xff8759ff,
            HOT = 0xffff7523;
    private final Vertex output;
    private final double time;

    @FunctionalInterface
    interface Vertex {
        void emit(float x, float y, float z, float u, float v, int color);
    }

    private FusionEffects(Vertex out, double time) {
        output = out;
        this.time = time;
    }

    static int phase(FusionUnit unit) {
        return unit.kind == FusionKind.CORE && !unit.isRemoved() && unit.getLevel() != null
                ? unit.getBlockState().getValue(FusionBlock.PHASE)
                : 0;
    }

    static void draw(int phase, double time, Vertex vertex) {
        var paths = new FusionEffects(vertex, time);
        if (phase == 1) paths.ignite();
        else if (phase == 2) paths.burn();
    }

    private void ignite() {
        double drift = (time % 16) / 16;
        for (int i = 0; i < 8; i++) {
            var ray = new Vec3((i & 1) == 0 ? 1 : -1, (i & 2) == 0 ? 1 : -1, (i & 4) == 0 ? 1 : -1);
            var normal = new Vec3(ray.z, 0, -ray.x).normalize();
            var side = ray.cross(normal).normalize();
            Vec3 a = ray.scale(.44), b = ray.scale(1.61);
            var pulse = ray.scale(1.56 - drift * 1.12);
            for (int axis = 0; axis < 2; axis++) {
                Vec3 plane = axis == 0 ? normal : side;
                strip(a, b, plane.scale(.155), LILAC);
                strip(a, b, plane.scale(.048), ICE);
                strip(pulse, pulse.add(ray.scale(.20)), plane.scale(.12), CYAN);
            }
        }
        orbit(1.45 - .6 * drift, .36, time * .05, .5, CYAN, .055, 0);
        orbit(1.45 - .6 * drift, -.36, time * .05, .5, CYAN, .055, 0);
    }

    private void burn() {
        double spin = time * .025;
        orbit(1.27 + .035 * Math.cos(time * .24), .14, spin, time * .11, HOT, .24, .028);
        orbit(1.05, .30, spin, -time * .08, 0xfff8a445, .07, .06);
        orbit(1.53, .89, spin, time * .076, CYAN, .086, 0);
        orbit(1.53, -.89, spin, -time * .076, CYAN, .086, 0);
    }

    /** A pair of crossing strips keeps the field visible from above as well as from the side. */
    private void orbit(
            double radius,
            double tilt,
            double spin,
            double start,
            int color,
            double width,
            double ripple) {
        Vec3 u = new Vec3(Math.cos(spin), 0, Math.sin(spin));
        Vec3 v = new Vec3(-u.z * Math.cos(tilt), Math.sin(tilt), u.x * Math.cos(tilt));
        Vec3 normal = u.cross(v);
        Vec3 last = null;
        for (int i = 0; i <= 64; i++) {
            double theta = start + i * TAU / 64;
            Vec3 radial = u.scale(Math.cos(theta)).add(v.scale(Math.sin(theta)));
            Vec3 next =
                    radial.scale(radius)
                            .add(normal.scale(ripple * Math.sin(5 * theta - time * .27)));
            if (last != null) {
                boolean flare = i % 16 <= 2;
                double w = flare ? width * 1.45 : width;
                int glow = flare ? ICE : color;
                Vec3 thickness = normal.scale(w);
                strip(last, next, thickness, glow);
                strip(last, next, radial.scale(w), glow);
                if (width > .10 || flare) strip(last, next, thickness.scale(.24), 0xfffffddd);
            }
            last = next;
        }
    }

    private void strip(Vec3 a, Vec3 b, Vec3 halfWidth, int tint) {
        Vec3 p = a.subtract(halfWidth),
                q = b.subtract(halfWidth),
                r = b.add(halfWidth),
                s = a.add(halfWidth);
        // Consistent two-sided emission on both immediate and deferred culling pipelines.
        vertex(p, 0, 0, tint);
        vertex(q, 1, 0, tint);
        vertex(r, 1, 1, tint);
        vertex(s, 0, 1, tint);
        vertex(s, 0, 1, tint);
        vertex(r, 1, 1, tint);
        vertex(q, 1, 0, tint);
        vertex(p, 0, 0, tint);
    }

    private void vertex(Vec3 v, float u, float t, int c) {
        output.emit((float) (.5 + v.x), (float) (.5 + v.y), (float) (.5 + v.z), u, t, c);
    }
}
