package com.ecolera.ecera.common.storage;

import static com.ecolera.ecera.common.giant.BlockFace.*;
import static com.ecolera.ecera.common.giant.GiantCornerPort.*;
import static org.junit.jupiter.api.Assertions.*;

import com.ecolera.ecera.common.giant.BlockFace;
import com.ecolera.ecera.common.giant.GiantCornerPort;
import com.ecolera.ecera.common.giant.GiantPortPermissions;
import com.ecolera.ecera.common.giant.PortAccessMode;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class ItemPortTest {
    @Test
    void exactlyEightFacesMatchTheNorthUpMapAndPartNumbers() {
        var found = EnumSet.noneOf(GiantCornerPort.class);
        for (int part = 0; part <= 27; part++) {
            assertNull(ItemPortSettings.at(part, null));
            for (var face : BlockFace.values()) {
                var port = ItemPortSettings.at(part, face);
                int x = (part - 1) % 3 - 1, z = (part - 1) / 3 % 3 - 1;
                boolean corner = part >= 1 && part <= 9 && Math.abs(x * z) == 1;
                if (corner && x * face.stepX() + z * face.stepZ() == 1) {
                    assertNotNull(port);
                    assertTrue(found.add(port));
                    assertEquals(face, ItemPortSettings.face(port));
                    assertEquals(x, ItemPortSettings.offset(port).x());
                    assertEquals(z, ItemPortSettings.offset(port).z());
                } else assertNull(port);
            }
        }
        assertEquals(EnumSet.allOf(GiantCornerPort.class), found);
        assertEquals(FRONT_RIGHT, ItemPortSettings.at(1, NORTH));
        assertEquals(RIGHT_FRONT, ItemPortSettings.at(1, WEST));
        assertNull(ItemPortSettings.port(-1));
        assertNull(ItemPortSettings.port(8));
    }

    @Test
    void independentAllowListsSurviveDisablingAndDoNotAffectTheOtherCornerFace() {
        var settings = new ItemPortSettings<String>();
        assertFalse(settings.configured());
        assertTrue(settings.allows(FRONT_RIGHT, true, "stone"));
        assertTrue(settings.setFilter(FRONT_RIGHT, 0, "pickaxe:1"));
        assertTrue(settings.setFilter(FRONT_RIGHT, 3, "stone"));
        assertFalse(settings.setFilter(FRONT_RIGHT, 1, "stone"));
        assertFalse(settings.setFilter(FRONT_RIGHT, 8, "ingot"));
        assertTrue(settings.setFilter(FRONT_RIGHT, 4, "stone"));
        assertTrue(settings.filteredOutput(FRONT_RIGHT));
        for (var mode : PortAccessMode.values()) {
            settings.modes().set(FRONT_RIGHT, mode);
            assertEquals(mode.allowsInput(), settings.allows(FRONT_RIGHT, false, "pickaxe:1"));
            assertEquals(mode.allowsInput(), settings.allows(FRONT_RIGHT, false, "stone"));
            assertFalse(settings.allows(FRONT_RIGHT, false, "pickaxe:2"));
            assertFalse(settings.allows(FRONT_RIGHT, true, "pickaxe:1"));
            assertEquals(mode.allowsOutput(), settings.allows(FRONT_RIGHT, true, "stone"));
            assertTrue(settings.allows(RIGHT_FRONT, true, "pickaxe:2"));
            assertTrue(settings.allows(RIGHT_FRONT, false, "pickaxe:2"));
        }
        settings.modes().set(RIGHT_BACK, PortAccessMode.BLOCKED);
        var wire = new GiantPortPermissions((short) settings.modes().packed());
        assertEquals(settings.modes(), wire);
        settings.modes().setPacked(0);
        assertTrue(settings.configured());
        for (int i = 0; i < 8; i++) assertTrue(settings.setFilter(FRONT_RIGHT, i, null));
        assertFalse(settings.configured());
        assertFalse(settings.filteredOutput(FRONT_RIGHT));
        assertTrue(settings.allows(FRONT_RIGHT, true, "pickaxe:2"));
    }

    @Test
    void simulationAndNestedRollbackRestoreRowOrderIndicesAndByteLimit() {
        var store = new CountedInventory<Integer>();
        store.insert(-1, 1, 1728, 8192);
        for (int i = 0; i < 126; i++) store.insert(i, 1, 0, 8192);
        long before = store.revision();
        assertEquals(1602, store.insert(127, Integer.MAX_VALUE, 0, 8192, true));
        assertEquals(126, store.used());
        assertEquals(before, store.revision());
        var original = rows(store);
        var undo = new ArrayList<Runnable>();
        var random = new Random(512);
        for (int i = 0; i < 5000; i++) {
            int id = random.nextInt(140);
            undo.add(store.itemUndo(id));
            if (random.nextBoolean()) store.insert(id, 1, 0, 8192);
            else store.take(false, store.itemIndex(id), 2);
            if (i % 16 == 15) {
                for (int j = 0; j < 5; j++) undo.remove(undo.size() - 1).run();
            }
        }
        while (!undo.isEmpty()) undo.remove(undo.size() - 1).run();
        assertEquals(original, rows(store));
        for (int i = 0; i < 126; i++) assertEquals(i, store.itemIndex(i));
        assertEquals(before, store.revision());
        assertEquals(126, store.used());
        assertEquals(1728, store.capacity());
        assertEquals(1, store.insert(127, 1, 0, 8192));
        assertEquals(0, store.insert(128, 1, 0, 1));
    }

    private static List<CountedInventory.Row<Integer>> rows(CountedInventory<Integer> store) {
        var result = new ArrayList<CountedInventory.Row<Integer>>();
        for (int i = 0; i < store.size(false); i++) result.add(store.row(false, i));
        return result;
    }
}
