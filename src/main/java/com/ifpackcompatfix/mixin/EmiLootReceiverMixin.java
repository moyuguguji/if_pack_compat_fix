package com.ifpackcompatfix.mixin;

import com.ifpackcompatfix.EmiLootClientHelper;
import fzzyhmstrs.emi_loot.client.LootReceiver;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = LootReceiver.class, remap = false)
public interface EmiLootReceiverMixin {

    @Inject(method = "readItemStack", at = @At("HEAD"), cancellable = true)
    private void ifPackCompatFix$safeReadItemStack(
            FriendlyByteBuf buf,
            CallbackInfoReturnable<ItemStack> cir
    ) {
        cir.setReturnValue(EmiLootClientHelper.readItemStackClient(buf));
    }
}
