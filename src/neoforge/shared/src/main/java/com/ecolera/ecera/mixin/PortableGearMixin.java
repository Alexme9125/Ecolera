package com.ecolera.ecera.mixin;

import com.ecolera.ecera.bridge.EceraElectricItem;
import com.machinera.mhera.audio.IndustrialSounds;
import com.machinera.mhera.content.PortableEquipment;
import com.machinera.mhera.equipment.JetpackMount;
import com.machinera.mhera.gameplay.PortableGear;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Bridges Ecolera electric items ({@link EceraElectricItem}, such as the three Solar Helmets)
 * into Machinera's {@link PortableGear} so they work natively in BatBox/CESU/MFE/MFSU charging slots,
 * charge pads, battery packs, right-click battery transfers, and powered armor impact absorption.
 */
@Mixin(value = PortableGear.class, remap = false)
public final class PortableGearMixin {

    @Shadow
    private static PortableEquipment type(ItemStack stack) {
        throw new AssertionError();
    }

    @Shadow
    private static void setStored(ItemStack stack, double amount) {
        throw new AssertionError();
    }

    @Inject(method = "acceptsCharge", at = @At("HEAD"), cancellable = true)
    private static void ecera$acceptsCharge(
            ItemStack stack, int tier, CallbackInfoReturnable<Boolean> cir) {
        if (stack.getItem() instanceof EceraElectricItem electric) {
            cir.setReturnValue(
                    electric.eceraTier(stack) <= tier
                            || (tier >= 1 && JetpackMount.installed(stack)));
        }
    }

    @Inject(method = "canDischarge", at = @At("HEAD"), cancellable = true)
    private static void ecera$canDischarge(
            ItemStack stack, int tier, CallbackInfoReturnable<Boolean> cir) {
        if (stack.getItem() instanceof EceraElectricItem electric) {
            cir.setReturnValue(electric.eceraCanProvide(stack) && electric.eceraTier(stack) <= tier);
        }
    }

    @Inject(method = "canSupplyCharge", at = @At("HEAD"), cancellable = true)
    private static void ecera$canSupplyCharge(
            ItemStack stack, int tier, CallbackInfoReturnable<Boolean> cir) {
        if (stack.getItem() instanceof EceraElectricItem electric) {
            cir.setReturnValue(
                    electric.eceraCanProvide(stack)
                            && electric.eceraTier(stack) <= tier
                            && electric.eceraStored(stack) > 0.0);
        }
    }

    @Inject(method = "chargeComplete", at = @At("HEAD"), cancellable = true)
    private static void ecera$chargeComplete(
            ItemStack stack, int tier, CallbackInfoReturnable<Boolean> cir) {
        if (stack.getItem() instanceof EceraElectricItem electric) {
            boolean main = electric.eceraTier(stack) <= tier;
            var pack = PortableEquipment.ELECTRIC_JETPACK;
            boolean mount = tier >= pack.tier && JetpackMount.installed(stack);
            cir.setReturnValue(
                    (main || mount)
                            && (!main || electric.eceraStored(stack) >= electric.eceraCapacity(stack))
                            && (!mount || JetpackMount.energy(stack) >= pack.capacity));
        }
    }

    @Inject(method = "charge", at = @At("HEAD"), cancellable = true)
    private static void ecera$charge(
            ItemStack stack, double offer, int tier, CallbackInfoReturnable<Double> cir) {
        if (stack.getItem() instanceof EceraElectricItem electric) {
            if (stack.getCount() != 1) {
                cir.setReturnValue(0.0);
                return;
            }
            double accepted = electric.eceraCharge(stack, offer, tier, false, false);
            double remaining = Math.max(0.0, offer - accepted);
            cir.setReturnValue(accepted + JetpackMount.charge(stack, remaining, tier));
        }
    }

    @Inject(
            method = "discharge(Lnet/minecraft/world/item/ItemStack;DDI)D",
            at = @At("HEAD"),
            cancellable = true)
    private static void ecera$discharge(
            ItemStack stack,
            double requested,
            double bufferCapacity,
            int tier,
            CallbackInfoReturnable<Double> cir) {
        if (stack.getItem() instanceof EceraElectricItem electric) {
            if (stack.getCount() != 1) {
                cir.setReturnValue(0.0);
                return;
            }
            cir.setReturnValue(electric.eceraDischarge(stack, requested, tier, false, false));
        }
    }

    @Inject(method = "stored", at = @At("HEAD"), cancellable = true)
    private static void ecera$stored(ItemStack stack, CallbackInfoReturnable<Double> cir) {
        if (stack.getItem() instanceof EceraElectricItem electric) {
            cir.setReturnValue(electric.eceraStored(stack));
        }
    }

    @Inject(method = "capacity", at = @At("HEAD"), cancellable = true)
    private static void ecera$capacity(ItemStack stack, CallbackInfoReturnable<Double> cir) {
        if (stack.getItem() instanceof EceraElectricItem electric) {
            cir.setReturnValue(electric.eceraCapacity(stack));
        }
    }

    @Inject(method = "electricalItem", at = @At("HEAD"), cancellable = true)
    private static void ecera$electricalItem(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack.getItem() instanceof EceraElectricItem) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "spend", at = @At("HEAD"), cancellable = true)
    private static void ecera$spend(
            ItemStack stack, double amount, CallbackInfoReturnable<Boolean> cir) {
        if (stack.getItem() instanceof EceraElectricItem electric) {
            if (electric.eceraCanProvide(stack) || !Double.isFinite(amount) || amount <= 0.0) {
                cir.setReturnValue(false);
                return;
            }
            double prior = electric.eceraStored(stack);
            if (prior < amount) {
                cir.setReturnValue(false);
                return;
            }
            electric.eceraSetStored(stack, prior - amount);
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "restoreEnergy", at = @At("HEAD"), cancellable = true)
    private static void ecera$restoreEnergy(ItemStack stack, double amount, CallbackInfo ci) {
        if (stack.getItem() instanceof EceraElectricItem electric) {
            double clamped =
                    Double.isFinite(amount)
                            ? Math.max(0.0, Math.min(electric.eceraCapacity(stack), amount))
                            : 0.0;
            electric.eceraSetStored(stack, clamped);
            ci.cancel();
        }
    }

    @Inject(method = "transfer", at = @At("HEAD"), cancellable = true)
    private static void ecera$transferToExternalConsumer(
            ItemStack source, ItemStack target, CallbackInfo ci) {
        if (!(target.getItem() instanceof EceraElectricItem consumer)
                || consumer.eceraCanProvide(target)
                || target.getCount() != 1) {
            return;
        }
        var provider = type(source);
        if (provider == null || !provider.canProvide()) {
            return;
        }
        if (provider.kind == PortableEquipment.Kind.DISPOSABLE) {
            double storedTarget = consumer.eceraStored(target);
            double room = consumer.eceraCapacity(target) - storedTarget;
            if (provider.tier >= consumer.eceraTier(target) && room >= provider.capacity) {
                consumer.eceraSetStored(target, storedTarget + provider.capacity);
                source.shrink(1);
            }
            ci.cancel();
            return;
        }
        double sourceStored = PortableGear.stored(source);
        double accepted =
                consumer.eceraCharge(
                        target, Math.min(provider.rate, sourceStored), provider.tier, false, false);
        if (accepted > 0.0) {
            setStored(source, sourceStored - accepted);
        }
        ci.cancel();
    }

    @Inject(method = "manualTransfer", at = @At("HEAD"), cancellable = true)
    private static void ecera$manualTransferToExternalConsumer(
            PlayerInteractEvent.RightClickItem event, CallbackInfo ci) {
        var source = event.getItemStack();
        var provider = type(source);
        if (provider == null || !provider.canProvide() || provider.wearable()) {
            return;
        }
        var player = event.getEntity();
        var target =
                player.getItemInHand(
                        event.getHand() == InteractionHand.MAIN_HAND
                                ? InteractionHand.OFF_HAND
                                : InteractionHand.MAIN_HAND);
        if (!(target.getItem() instanceof EceraElectricItem consumer)
                || consumer.eceraCanProvide(target)
                || target.getCount() != 1) {
            return;
        }
        if (provider.tier < consumer.eceraTier(target)
                || PortableGear.stored(source) <= 0.0
                || consumer.eceraStored(target) >= consumer.eceraCapacity(target)) {
            return;
        }
        if (player.level() instanceof ServerLevel level) {
            double before = consumer.eceraStored(target);
            if (provider.kind == PortableEquipment.Kind.DISPOSABLE) {
                double room = consumer.eceraCapacity(target) - before;
                if (room >= provider.capacity) {
                    consumer.eceraSetStored(target, before + provider.capacity);
                    source.shrink(1);
                }
            } else {
                double sourceStored = PortableGear.stored(source);
                double accepted =
                        consumer.eceraCharge(
                                target,
                                Math.min(provider.rate, sourceStored),
                                provider.tier,
                                false,
                                false);
                if (accepted > 0.0) {
                    setStored(source, sourceStored - accepted);
                }
            }
            if (consumer.eceraStored(target) > before) {
                IndustrialSounds.play(level, player.blockPosition(), "item.battery.use");
            }
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        ci.cancel();
    }
}
