package com.ifpackcompatfix.mixin;

import com.ifpackcompatfix.EmiLootCodecHelper;
import fzzyhmstrs.emi_loot.server.LootSender;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = LootSender.class, remap = false)
public interface EmiLootSenderMixin {

    @Inject(method = "writeItemStack", at = @At("HEAD"), cancellable = true)
    private void ifPackCompatFix$safeWriteItemStack(
            FriendlyByteBuf buf,
            ItemStack stack,
            Level world,
            CallbackInfo ci
    ) {
        EmiLootCodecHelper.writeItemStackSafe(buf, stack, world);
        ci.cancel();
    }
}
