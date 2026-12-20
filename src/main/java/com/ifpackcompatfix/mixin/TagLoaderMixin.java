package com.ifpackcompatfix.mixin;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.ifpackcompatfix.IfPackCompatFixMod;
import com.ifpackcompatfix.TagFixHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagLoader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.io.Reader;
import java.util.List;
import java.util.Map;

/**
 * Priority 900 ensures our @At("RETURN") hook executes BEFORE KubeJS's TagLoaderMixin (default priority 1000),
 * so both vanilla TagLoader.build and KubeJS see the repaired optional entries.
 */
@Mixin(value = TagLoader.class, priority = 900)
public abstract class TagLoaderMixin {

    @Redirect(
            method = "load",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/google/gson/JsonParser;parseReader(Ljava/io/Reader;)Lcom/google/gson/JsonElement;"
            )
    )
    private JsonElement ifPackCompatFix$handleEmptyTagJson(Reader reader) {
        return TagFixHelper.ensureValidTagJson(JsonParser.parseReader(reader));
    }

    @Inject(method = "load", at = @At("RETURN"))
    private void ifPackCompatFix$softenBrokenCompatTagEntries(
            ResourceManager resourceManager,
            CallbackInfoReturnable<Map<ResourceLocation, List<TagLoader.EntryWithSource>>> cir
    ) {
        int softened = TagFixHelper.softenBrokenPackEntries(cir.getReturnValue());
        if (softened > 0) {
            IfPackCompatFixMod.LOGGER.debug(
                    "[{}] Softened {} required compat tag entry reference(s) to optional.",
                    IfPackCompatFixMod.MOD_ID,
                    softened
            );
        }
    }
}
