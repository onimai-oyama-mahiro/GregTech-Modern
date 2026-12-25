package com.gregtechceu.gtceu.core.mixins.client.mui;

import net.neoforged.neoforge.client.event.InputEvent;

import brachy.modularui.api.MCHelper;
import brachy.modularui.factory.inventory.InventoryTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = InventoryTypes.class, remap = false)
public class InventoryTypesMixin {

    /**
     * ModularUI registers a global key handler that visits the inventory of {@link MCHelper#getPlayer()}.
     * Ixeris can replay the key event while no local player exists (for example in the create-world seed
     * field), making vanilla dispatch a null player to the visitor and crashing. Skip the handler in that case.
     */
    @Inject(method = "onKeyInput", at = @At("HEAD"), cancellable = true, remap = false)
    private static void gtceu$skipWithoutPlayer(InputEvent.Key event, CallbackInfo ci) {
        if (MCHelper.getPlayer() == null) {
            ci.cancel();
        }
    }
}
