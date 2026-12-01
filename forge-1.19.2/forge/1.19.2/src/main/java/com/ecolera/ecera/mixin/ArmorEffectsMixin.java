package com.ecolera.ecera.mixin;

import com.ecolera.ecera.bridge.EceraArmorSuitBridge;
import com.machinera.mhera.equipment.ArmorEffects;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Allows Ecolera armor items implementing {@link EceraArmorSuitBridge} (Advanced Solar Helmet as
 * Nano; Hybrid & Ultimate Hybrid Solar Helmets as Quantum) to complete Machinera Nano/Quantum sets.
 */
@Mixin(value = ArmorEffects.class, remap = false)
public final class ArmorEffectsMixin {

    @Unique
    private static final Logger ECC2_LOG = LoggerFactory.getLogger(ArmorEffectsMixin.class);

    @Unique
    private static final EquipmentSlot[] ECC2_ARMOR_SLOTS = {
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    @Unique private static volatile Object ecera$nanoSuit;
    @Unique private static volatile Object ecera$quantumSuit;
    @Unique private static volatile MethodHandle ecera$suitLookup;
    @Unique private static volatile boolean ecera$handlesResolved;
    @Unique private static volatile boolean ecera$handlesFailed;

    @Inject(method = "suit", at = @At("HEAD"), cancellable = true)
    private static void ecera$suitForBridgeArmor(
            ItemStack stack, CallbackInfoReturnable<Object> cir) {
        if (stack.getItem() instanceof EceraArmorSuitBridge bridge) {
            cir.setReturnValue(ecera$toNativeSuit(bridge.eceraSuitClass(stack)));
        }
    }

    @Inject(method = "completeSuit", at = @At("HEAD"), cancellable = true)
    private static void ecera$completeSuitWithBridgeArmor(
            LivingEntity wearer, CallbackInfoReturnable<Object> cir) {
        boolean hasBridgePiece = false;
        for (var slot : ECC2_ARMOR_SLOTS) {
            if (wearer.getItemBySlot(slot).getItem() instanceof EceraArmorSuitBridge) {
                hasBridgePiece = true;
                break;
            }
        }
        if (!hasBridgePiece) {
            return;
        }
        Object material = ecera$resolveSuit(wearer.getItemBySlot(EquipmentSlot.HEAD));
        if (material == null) {
            cir.setReturnValue(null);
            return;
        }
        for (var slot : ECC2_ARMOR_SLOTS) {
            var stack = wearer.getItemBySlot(slot);
            if (ecera$resolveSuit(stack) != material) {
                cir.setReturnValue(null);
                return;
            }
            boolean validPiece =
                    (stack.getItem() instanceof ArmorEffects.Wearable wearable
                                    && wearable.piece().slot() == slot)
                            || (stack.getItem() instanceof EceraArmorSuitBridge bridge
                                    && bridge.eceraArmorSlot(stack) == slot);
            if (!validPiece) {
                cir.setReturnValue(null);
                return;
            }
        }
        cir.setReturnValue(material);
    }

    @Unique
    private static Object ecera$toNativeSuit(EceraArmorSuitBridge.SuitClass suitClass) {
        if (suitClass == null || suitClass == EceraArmorSuitBridge.SuitClass.NONE) {
            return null;
        }
        if (!ecera$ensureHandles()) {
            return null;
        }
        return switch (suitClass) {
            case NANO -> ecera$nanoSuit;
            case QUANTUM -> ecera$quantumSuit;
            case NONE -> null;
        };
    }

    @Unique
    private static Object ecera$resolveSuit(ItemStack stack) {
        if (stack.getItem() instanceof EceraArmorSuitBridge bridge) {
            return ecera$toNativeSuit(bridge.eceraSuitClass(stack));
        }
        if (!ecera$ensureHandles()) {
            return null;
        }
        try {
            return ecera$suitLookup.invoke(stack);
        } catch (Throwable failure) {
            ECC2_LOG.error("Failed to resolve Machinera ArmorEffects.suit", failure);
            return null;
        }
    }

    @Unique
    private static boolean ecera$ensureHandles() {
        if (ecera$handlesResolved) {
            return true;
        }
        if (ecera$handlesFailed) {
            return false;
        }
        try {
            var lookup = MethodHandles.lookup();
            var suitClass = Class.forName("com.machinera.mhera.equipment.ArmorEffects$Suit");
            var suitLookup = MethodHandles.privateLookupIn(suitClass, lookup);
            ecera$nanoSuit = suitLookup.findStaticGetter(suitClass, "NANO", suitClass).invoke();
            ecera$quantumSuit =
                    suitLookup.findStaticGetter(suitClass, "QUANTUM", suitClass).invoke();
            var effectsLookup = MethodHandles.privateLookupIn(ArmorEffects.class, lookup);
            ecera$suitLookup =
                    effectsLookup.findStatic(
                            ArmorEffects.class,
                            "suit",
                            MethodType.methodType(suitClass, ItemStack.class));
            ecera$handlesResolved = true;
            return true;
        } catch (Throwable failure) {
            ecera$handlesFailed = true;
            ECC2_LOG.error("Failed to bind ArmorEffects.Suit handles", failure);
            return false;
        }
    }
}
