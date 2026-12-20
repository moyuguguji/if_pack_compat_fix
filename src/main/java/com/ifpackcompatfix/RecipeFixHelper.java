package com.ifpackcompatfix;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Repairs fixable broken recipes (such as bew76:wrench and kaleidoscope_nether:pot/gilded_barbaric_roast)
 * and strips unfixable compat recipes referencing uninstalled mods or unregistered items
 * before KubeJS and RecipeManager attempt to parse them.
 */
public final class RecipeFixHelper {
    private static final ResourceLocation BEW76_WRENCH =
            ResourceLocation.fromNamespaceAndPath("bew76", "wrench");

    /**
     * Namespaces whose recipes are unconditionally bundled in compat packs (e.g. kaleidoscope_compat packs/always)
     * without neoforge:conditions checks. If the owning mod is not installed, these recipes cannot load.
     */
    private static final Set<String> UNLOADED_COMPAT_NAMESPACES = Set.of(
            "farmersdelight",
            "corn_delight",
            "trailandtales_delight",
            "pineapple_delight"
    );

    /**
     * Namespaces where some bundled recipes reference unregistered items or uninstalled compat items.
     */
    private static final Set<String> VALIDATE_ITEM_NAMESPACES = Set.of(
            "kaleidoscope_cookery",
            "kaleidoscope_nether",
            "cataclysm",
            "exposure_expanded"
    );

    private RecipeFixHelper() {
    }

    public record SanitizeResult(int repairedCount, int removedCount) {
    }

    public static SanitizeResult sanitizeRecipes(
            Map<ResourceLocation, JsonElement> recipes,
            Predicate<String> modLoaded,
            Predicate<ResourceLocation> itemExists
    ) {
        if (recipes == null || recipes.isEmpty()) {
            return new SanitizeResult(0, 0);
        }

        int repaired = 0;
        int removed = 0;

        Iterator<Map.Entry<ResourceLocation, JsonElement>> it = recipes.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<ResourceLocation, JsonElement> mapEntry = it.next();
            ResourceLocation recipeId = mapEntry.getKey();
            JsonElement element = mapEntry.getValue();
            if (recipeId == null || element == null || !element.isJsonObject()) {
                continue;
            }

            JsonObject json = element.getAsJsonObject();
            String namespace = recipeId.getNamespace();

            // 1. Repair bew76:wrench (uses legacy 1.20 "item" key instead of 1.21 "id" key in result)
            if (BEW76_WRENCH.equals(recipeId)) {
                if (repairLegacyResultItemKey(json)) {
                    repaired++;
                }
                continue;
            }

            // 2. Skip compat recipes belonging to uninstalled delight mods
            if (UNLOADED_COMPAT_NAMESPACES.contains(namespace) && !modLoaded.test(namespace)) {
                it.remove();
                removed++;
                continue;
            }

            // 3. Repair or filter recipes in affected namespaces with unregistered items
            if (VALIDATE_ITEM_NAMESPACES.contains(namespace)) {
                int prunedAlternatives = pruneMissingIngredientAlternatives(json, itemExists);
                if (prunedAlternatives > 0) {
                    repaired++;
                }
                if (!hasValidItemReferences(json, itemExists)) {
                    it.remove();
                    removed++;
                }
            }
        }

        return new SanitizeResult(repaired, removed);
    }

    private static boolean repairLegacyResultItemKey(JsonObject recipe) {
        JsonElement resultElem = recipe.get("result");
        if (resultElem == null || !resultElem.isJsonObject()) {
            return false;
        }
        JsonObject result = resultElem.getAsJsonObject();
        if (!result.has("id") && result.has("item") && result.get("item").isJsonPrimitive()) {
            result.addProperty("id", result.get("item").getAsString());
            result.remove("item");
            return true;
        }
        return false;
    }

    /**
     * For recipes with ingredient alternative arrays (like kaleidoscope_nether:pot/gilded_barbaric_roast
     * referencing removed kaleidoscope_cookery:raw_donkey_meat), prunes missing item entries
     * while preserving all remaining valid alternatives.
     */
    private static int pruneMissingIngredientAlternatives(JsonObject recipe, Predicate<ResourceLocation> itemExists) {
        int pruned = 0;
        pruned += pruneInIngredientList(recipe.get("ingredients"), itemExists);
        JsonElement keyElem = recipe.get("key");
        if (keyElem != null && keyElem.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : keyElem.getAsJsonObject().entrySet()) {
                if (entry.getValue().isJsonArray()) {
                    pruned += pruneAlternativeArray(entry.getValue().getAsJsonArray(), itemExists);
                }
            }
        }
        return pruned;
    }

    private static int pruneInIngredientList(JsonElement ingredientsElem, Predicate<ResourceLocation> itemExists) {
        if (ingredientsElem == null || !ingredientsElem.isJsonArray()) {
            return 0;
        }
        int pruned = 0;
        for (JsonElement elem : ingredientsElem.getAsJsonArray()) {
            if (elem.isJsonArray()) {
                pruned += pruneAlternativeArray(elem.getAsJsonArray(), itemExists);
            }
        }
        return pruned;
    }

    private static int pruneAlternativeArray(JsonArray alternatives, Predicate<ResourceLocation> itemExists) {
        if (alternatives.size() <= 1) {
            return 0;
        }
        int validCount = 0;
        for (JsonElement alt : alternatives) {
            if (isValidIngredientObject(alt, itemExists)) {
                validCount++;
            }
        }
        if (validCount == 0 || validCount == alternatives.size()) {
            return 0;
        }
        int pruned = 0;
        for (int i = alternatives.size() - 1; i >= 0; i--) {
            if (!isValidIngredientObject(alternatives.get(i), itemExists)) {
                alternatives.remove(i);
                pruned++;
            }
        }
        return pruned;
    }

    private static boolean hasValidItemReferences(JsonObject recipe, Predicate<ResourceLocation> itemExists) {
        // Check result
        if (recipe.has("result") && !isValidResultElement(recipe.get("result"), itemExists)) {
            return false;
        }
        // Check carrier (kaleidoscope_cookery pot/stockpot)
        if (recipe.has("carrier") && !isValidIngredientElement(recipe.get("carrier"), itemExists)) {
            return false;
        }
        // Check single ingredient (millstone / chopping / smelting)
        if (recipe.has("ingredient") && !isValidIngredientElement(recipe.get("ingredient"), itemExists)) {
            return false;
        }
        // Check ingredients array
        if (recipe.has("ingredients") && recipe.get("ingredients").isJsonArray()) {
            for (JsonElement elem : recipe.getAsJsonArray("ingredients")) {
                if (!isValidIngredientElement(elem, itemExists)) {
                    return false;
                }
            }
        }
        // Check shaped crafting key map
        if (recipe.has("key") && recipe.get("key").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : recipe.getAsJsonObject("key").entrySet()) {
                if (!isValidIngredientElement(entry.getValue(), itemExists)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean isValidResultElement(JsonElement resultElem, Predicate<ResourceLocation> itemExists) {
        if (resultElem == null || resultElem.isJsonNull()) {
            return true;
        }
        if (resultElem.isJsonPrimitive() && resultElem.getAsJsonPrimitive().isString()) {
            return isExistingItemId(resultElem.getAsString(), itemExists);
        }
        if (resultElem.isJsonObject()) {
            JsonObject obj = resultElem.getAsJsonObject();
            if (obj.has("id") && obj.get("id").isJsonPrimitive() && obj.get("id").getAsJsonPrimitive().isString()) {
                return isExistingItemId(obj.get("id").getAsString(), itemExists);
            }
            if (obj.has("item") && obj.get("item").isJsonPrimitive() && obj.get("item").getAsJsonPrimitive().isString()) {
                return isExistingItemId(obj.get("item").getAsString(), itemExists);
            }
        }
        return true;
    }

    private static boolean isValidIngredientElement(JsonElement elem, Predicate<ResourceLocation> itemExists) {
        if (elem == null || elem.isJsonNull()) {
            return true;
        }
        if (elem.isJsonArray()) {
            JsonArray arr = elem.getAsJsonArray();
            if (arr.isEmpty()) {
                return false;
            }
            for (JsonElement item : arr) {
                if (!isValidIngredientObject(item, itemExists)) {
                    return false;
                }
            }
            return true;
        }
        return isValidIngredientObject(elem, itemExists);
    }

    private static boolean isValidIngredientObject(JsonElement elem, Predicate<ResourceLocation> itemExists) {
        if (elem == null || !elem.isJsonObject()) {
            return true;
        }
        JsonObject obj = elem.getAsJsonObject();
        if (obj.has("item") && obj.get("item").isJsonPrimitive() && obj.get("item").getAsJsonPrimitive().isString()) {
            return isExistingItemId(obj.get("item").getAsString(), itemExists);
        }
        return true;
    }

    private static boolean isExistingItemId(String rawId, Predicate<ResourceLocation> itemExists) {
        ResourceLocation parsed = ResourceLocation.tryParse(rawId);
        return parsed != null && itemExists.test(parsed);
    }
}
