package com.ifpackcompatfix;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Client-only bridge that supplies the active client RegistryAccess when decoding EMI Loot ItemStacks.
 */
public final class EmiLootClientHelper {
    private EmiLootClientHelper() {
    }

    public static ItemStack readItemStackClient(FriendlyByteBuf buf) {
        return EmiLootCodecHelper.readItemStackSafe(buf, getClientRegistryAccess());
    }

    @Nullable
    private static HolderLookup.Provider getClientRegistryAccess() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            return mc.level.registryAccess();
        }
        ClientPacketListener connection = mc.getConnection();
        if (connection != null) {
            return connection.registryAccess();
        }
        return null;
    }
}
