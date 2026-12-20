package com.ifpackcompatfix.mixin;

import com.google.gson.JsonElement;
import com.ifpackcompatfix.IfPackCompatFixMod;
import com.ifpackcompatfix.RecipeFixHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * Priority 500 ensures our @At("HEAD") hook is applied and executes BEFORE KubeJS's RecipeManagerMixin (priority 1100),
 * preventing both KubeJS warnings/errors and RecipeManager errors for broken compat recipes while repairing fixable ones.
 */
@Mixin(value = RecipeManager.class, priority = 500)
public abstract class RecipeManagerMixin {

    @Inject(
            method = "apply(Ljava/util/Map;Lnet/minecraft/server/packs/resources/ResourceManager;Lnet/minecraft/util/profiling/ProfilerFiller;)V",
            at = @At("HEAD")
    )
    private void ifPackCompatFix$sanitizeRecipes(
            Map<ResourceLocation, JsonElement> object,
            ResourceManager resourceManager,
            ProfilerFiller profiler,
            CallbackInfo ci
    ) {
        RecipeFixHelper.SanitizeResult result = RecipeFixHelper.sanitizeRecipes(
                object,
                modId -> ModList.get().isLoaded(modId),
                BuiltInRegistries.ITEM::containsKey
        );
        if (result.repairedCount() > 0 || result.removedCount() > 0) {
            IfPackCompatFixMod.LOGGER.info(
                    "[{}] Recipe sanitizer: repaired {} recipe(s), skipped {} invalid compat recipe(s).",
                    IfPackCompatFixMod.MOD_ID,
                    result.repairedCount(),
                    result.removedCount()
            );
        }
    }
}
