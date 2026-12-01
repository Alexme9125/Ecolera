package com.ecolera.ecera.bridge;

import com.machinera.mhera.logistics.CellFamily;
import com.machinera.mhera.logistics.CellItem;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Bridge helper giving Ecolera named fluid cells and Mixins clean access to Machinera's
 * package-private {@link CellItem} and {@link CellFamily} helpers.
 */
public final class EceraCellHelper {

    private static final Logger LOG = LoggerFactory.getLogger(EceraCellHelper.class);

    private static volatile MethodHandle contentsHandle;
    private static volatile MethodHandle withContentsHandle;
    private static volatile MethodHandle familyOfHandle;
    private static volatile MethodHandle familyAdmitsHandle;
    private static volatile boolean bound;
    private static volatile boolean failed;

    private EceraCellHelper() {}

    /** Reads the {@link FluidStack} contained in any Machinera or Ecolera fluid cell. */
    public static FluidStack readContents(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return FluidStack.EMPTY;
        }
        if (ensureBound()) {
            try {
                return (FluidStack) contentsHandle.invoke(stack);
            } catch (Throwable failure) {
                LOG.error("Failed to invoke Machinera CellItem.contents", failure);
            }
        }
        String fluidId = EceraExternalRecipes.fluidForNamedCell(EceraBridgePlatform.itemId(stack));
        return fluidId == null
                ? FluidStack.EMPTY
                : EceraBridgePlatform.fluidStack(fluidId, CellFamily.CAPACITY);
    }

    /** Updates fluid contents on any Machinera or Ecolera cell, retyping to/from named cells. */
    public static ItemStack withContents(ItemStack stack, FluidStack fluid) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (ensureBound()) {
            try {
                return (ItemStack) withContentsHandle.invoke(stack, fluid);
            } catch (Throwable failure) {
                LOG.error("Failed to invoke Machinera CellItem.withContents", failure);
            }
        }
        return stack.copy();
    }

    /** Returns whether the cell stack's {@link CellFamily} admits {@code fluid}. */
    public static boolean cellAdmits(ItemStack cellStack, FluidStack fluid) {
        if (cellStack == null || cellStack.isEmpty() || fluid == null || fluid.isEmpty()) {
            return false;
        }
        String itemId = EceraBridgePlatform.itemId(cellStack);
        String fluidId = EceraBridgePlatform.fluidId(fluid);
        if (ensureBound()) {
            try {
                CellFamily family = (CellFamily) familyOfHandle.invoke(itemId);
                return (boolean) familyAdmitsHandle.invoke(family, fluidId);
            } catch (Throwable failure) {
                LOG.error("Failed to invoke Machinera CellFamily admission check", failure);
            }
        }
        Boolean basic = EceraExternalRecipes.isBasicNamedCell(itemId);
        if (Boolean.TRUE.equals(basic)) {
            return EceraExternalRecipes.basicCellAdmits(fluidId);
        }
        return true;
    }

    private static boolean ensureBound() {
        if (bound) {
            return true;
        }
        if (failed) {
            return false;
        }
        try {
            var base = MethodHandles.lookup();
            var cellLookup = MethodHandles.privateLookupIn(CellItem.class, base);
            contentsHandle =
                    cellLookup.findStatic(
                            CellItem.class,
                            "contents",
                            MethodType.methodType(FluidStack.class, ItemStack.class));
            withContentsHandle =
                    cellLookup.findStatic(
                            CellItem.class,
                            "withContents",
                            MethodType.methodType(
                                    ItemStack.class, ItemStack.class, FluidStack.class));
            var familyLookup = MethodHandles.privateLookupIn(CellFamily.class, base);
            familyOfHandle =
                    familyLookup.findStatic(
                            CellFamily.class,
                            "of",
                            MethodType.methodType(CellFamily.class, String.class));
            familyAdmitsHandle =
                    familyLookup.findVirtual(
                            CellFamily.class,
                            "admits",
                            MethodType.methodType(boolean.class, String.class));
            bound = true;
            return true;
        } catch (Throwable failure) {
            failed = true;
            LOG.error("Failed to bind Machinera CellItem/CellFamily handles", failure);
            return false;
        }
    }
}
