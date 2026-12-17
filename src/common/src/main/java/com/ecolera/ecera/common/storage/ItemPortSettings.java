package com.ecolera.ecera.common.storage;

import com.ecolera.ecera.common.giant.BlockFace;
import com.ecolera.ecera.common.giant.BlockPos3;
import com.ecolera.ecera.common.giant.GiantCornerPort;
import com.ecolera.ecera.common.giant.GiantPortPermissions;
import com.ecolera.ecera.common.giant.PortAccessMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The compressor has no front. Both the menu map and the saved port indices use north as up,
 * regardless of which frame was placed last. Each face has two independent, exact allow lists.
 */
public final class ItemPortSettings<K> {
    public static final int PER_DIRECTION = 4;
    public static final int PER_PORT = PER_DIRECTION * 2;
    private static final GiantCornerPort[] PORTS = GiantCornerPort.values();
    public static final int COUNT = PORTS.length;
    private static final GiantCornerPort[][] FACES =
            new GiantCornerPort[10][BlockFace.values().length];

    static {
        for (var port : PORTS) {
            var offset = offset(port);
            FACES[5 + offset.x() + offset.z() * 3][face(port).ordinal()] = port;
        }
    }

    private final GiantPortPermissions modes = new GiantPortPermissions();
    private final List<K> filters = new ArrayList<>(Collections.nCopies(COUNT * PER_PORT, null));

    /** The side of the corner block that a pipe must touch. */
    public static BlockFace face(GiantCornerPort port) {
        return port.worldFace(BlockFace.NORTH);
    }

    /** The corner position relative to the bottom-center frame. */
    public static BlockPos3 offset(GiantCornerPort port) {
        return port.cornerOffset(BlockFace.NORTH);
    }

    /** Only the eight outward horizontal faces of parts 1, 3, 7 and 9 are item ports. */
    public static GiantCornerPort at(int part, BlockFace face) {
        return part > 0 && part < FACES.length && face != null ? FACES[part][face.ordinal()] : null;
    }

    /** Decodes an untrusted zero-based menu selection. */
    public static GiantCornerPort port(int index) {
        return index >= 0 && index < COUNT ? PORTS[index] : null;
    }

    /** The same compact mask used by the giant processing machines. */
    public GiantPortPermissions modes() {
        return modes;
    }

    /** True if an empty machine still has settings to carry through a repair. */
    public boolean configured() {
        return modes.packed() != 0 || filters.stream().anyMatch(java.util.Objects::nonNull);
    }

    /** Input examples occupy cells 0..3, output examples occupy cells 4..7. */
    public K filter(GiantCornerPort port, int cell) {
        return filters.get(
                port.ordinal() * PER_PORT + java.util.Objects.checkIndex(cell, PER_PORT));
    }

    /** Set one example, or remove it with null. Duplicate examples would expose a row twice. */
    public boolean setFilter(GiantCornerPort port, int cell, K key) {
        if (cell < 0 || cell >= PER_PORT) return false;
        int start = cell < PER_DIRECTION ? 0 : PER_DIRECTION;
        if (key != null) {
            for (int i = start; i < start + PER_DIRECTION; i++) {
                if (i != cell && key.equals(filter(port, i))) return false;
            }
        }
        filters.set(port.ordinal() * PER_PORT + cell, key);
        return true;
    }

    /** Empty lists pass every identity. Disabled directions retain their examples. */
    public boolean allows(GiantCornerPort port, boolean output, K key) {
        if (key == null || port == null) return false;
        PortAccessMode mode = modes.get(port);
        if (output ? !mode.allowsOutput() : !mode.allowsInput()) return false;
        int start = output ? PER_DIRECTION : 0;
        boolean any = false;
        for (int i = start; i < start + PER_DIRECTION; i++) {
            K example = filter(port, i);
            if (example == null) continue;
            if (example.equals(key)) return true;
            any = true;
        }
        return !any;
    }

    /** Filtered outputs can look up four keys directly, even in a full 16,384-type store. */
    public boolean filteredOutput(GiantCornerPort port) {
        for (int i = PER_DIRECTION; i < PER_PORT; i++) if (filter(port, i) != null) return true;
        return false;
    }
}
