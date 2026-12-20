package com.ifpackcompatfix;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Registry-aware, exception-safe ItemStack wire codec helpers for EMI Loot packets.
 * Fixes NoSuchElementException in EitherHolder.<init> caused by decoding/encoding
 * DataComponentPatch with raw NbtOps.INSTANCE instead of RegistryOps.
 */
public final class EmiLootCodecHelper {
    private EmiLootCodecHelper() {
    }

    public static void writeItemStackSafe(FriendlyByteBuf buf, ItemStack stack, @Nullable Level level) {
        buf.writeVarInt(BuiltInRegistries.ITEM.getId(stack.getItem()));
        buf.writeVarInt(stack.getCount());

        DataComponentPatch patch = stack.getComponentsPatch();
        if (patch.isEmpty()) {
            buf.writeBoolean(false);
            return;
        }

        DynamicOps<Tag> ops = createOps(level != null ? level.registryAccess() : null);
        try {
            DataResult<Tag> result = DataComponentPatch.CODEC.encodeStart(ops, patch);
            Tag encoded = result.result().orElse(null);
            if (encoded instanceof CompoundTag compoundTag) {
                buf.writeBoolean(true);
                buf.writeNbt(compoundTag);
                return;
            }
        } catch (Throwable t) {
            IfPackCompatFixMod.LOGGER.debug(
                    "[{}] Skipping unencodable DataComponentPatch for EMI Loot item {}: {}",
                    IfPackCompatFixMod.MOD_ID,
                    BuiltInRegistries.ITEM.getKey(stack.getItem()),
                    t.getMessage()
            );
        }
        buf.writeBoolean(false);
    }

    public static ItemStack readItemStackSafe(FriendlyByteBuf buf, @Nullable HolderLookup.Provider registryAccess) {
        Holder<Item> item = BuiltInRegistries.ITEM.wrapAsHolder(BuiltInRegistries.ITEM.byId(buf.readVarInt()));
        int count = buf.readVarInt();

        if (!buf.readBoolean()) {
            return new ItemStack(item, count);
        }

        // Always read the NBT payload first so the FriendlyByteBuf reader index remains aligned.
        CompoundTag nbt = buf.readNbt();
        if (nbt == null) {
            return new ItemStack(item, count);
        }

        DataComponentPatch patch = decodePatchSafe(nbt, registryAccess);
        return patch.isEmpty() ? new ItemStack(item, count) : new ItemStack(item, count, patch);
    }

    public static DataComponentPatch decodePatchSafe(CompoundTag nbt, @Nullable HolderLookup.Provider registryAccess) {
        DynamicOps<Tag> ops = createOps(registryAccess);
        try {
            DataResult<DataComponentPatch> result = DataComponentPatch.CODEC.parse(ops, nbt);
            return result.result().orElse(DataComponentPatch.EMPTY);
        } catch (Throwable t) {
            IfPackCompatFixMod.LOGGER.debug(
                    "[{}] Recovered from EMI Loot DataComponentPatch decode exception ({}): {}",
                    IfPackCompatFixMod.MOD_ID,
                    t.getClass().getSimpleName(),
                    t.getMessage()
            );
            return DataComponentPatch.EMPTY;
        }
    }

    private static DynamicOps<Tag> createOps(@Nullable HolderLookup.Provider registryAccess) {
        return registryAccess != null
                ? registryAccess.createSerializationContext(NbtOps.INSTANCE)
                : NbtOps.INSTANCE;
    }
}
