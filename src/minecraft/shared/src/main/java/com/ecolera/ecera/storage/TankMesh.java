package com.ecolera.ecera.storage;

import net.minecraft.core.Direction;

/** A single continuous fluid volume for all 27 blocks. UVs repeat once per frame. */
final class TankMesh {
    private TankMesh() {}

    interface Vertex {
        void emit(float x, float y, float z, float u, float v, Direction normal);
    }

    static boolean visible(StorageUnit unit) {
        return unit.visibleAmount > 0
                && unit.visibleFluid > 0
                && unit.kind.tank()
                && unit.getBlockState().getValue(StorageBlock.PART) == StorageBlock.CORE;
    }

    static void draw(float fraction, boolean gas, Vertex vertex) {
        float low = -.94f, high = 1.94f, step = (high - low) / 3;
        float depth = Math.max(.015f, Math.min(1, fraction) * (high - low));
        float bottom = gas ? high + 1 - depth : low + 1;
        float top = bottom + depth;
        for (int i = 0; i < 3; i++) {
            float x = low + i * step;
            for (int j = 0; j < 3; j++) {
                float z = low + j * step;
                quad(vertex, Direction.UP, x, top, z + step, step, 0, 0, -step, 1);
                quad(vertex, Direction.DOWN, x, bottom, z, step, 0, 0, step, 1);
                float y = bottom + j * step;
                float h = Math.min(step, top - y);
                if (h <= .0001f) continue;
                quad(vertex, Direction.SOUTH, x, y, high, step, 0, h, 0, h / step);
                quad(vertex, Direction.NORTH, x + step, y, low, -step, 0, h, 0, h / step);
                quad(vertex, Direction.EAST, high, y, x + step, 0, -step, h, 0, h / step);
                quad(vertex, Direction.WEST, low, y, x, 0, step, h, 0, h / step);
            }
        }
    }

    private static void quad(
            Vertex v,
            Direction normal,
            float x,
            float y,
            float z,
            float dx,
            float dz,
            float height,
            float length,
            float uv) {
        v.emit(x, y, z, 0, 1, normal);
        v.emit(x + dx, y, z + dz, 1, 1, normal);
        v.emit(x + dx, y + height, z + dz + length, 1, 1 - uv, normal);
        v.emit(x, y + height, z + length, 0, 1 - uv, normal);
    }
}
