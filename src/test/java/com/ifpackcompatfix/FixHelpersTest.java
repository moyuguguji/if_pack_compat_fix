package com.ifpackcompatfix;

import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagLoader;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class FixHelpersTest {

    @Test
    void emptyTagJsonIsReplacedWithEmptyValuesObject() {
        JsonElement fixedNull = TagFixHelper.ensureValidTagJson(null);
        assertTrue(fixedNull.isJsonObject());
        assertTrue(fixedNull.getAsJsonObject().has("values"));
        assertEquals(0, fixedNull.getAsJsonObject().getAsJsonArray("values").size());

        JsonElement fixedJsonNull = TagFixHelper.ensureValidTagJson(JsonNull.INSTANCE);
        assertTrue(fixedJsonNull.isJsonObject());
        assertEquals(0, fixedJsonNull.getAsJsonObject().getAsJsonArray("values").size());

        JsonElement existing = JsonParser.parseString("{\"values\":[\"minecraft:stone\"]}");
        assertSame(existing, TagFixHelper.ensureValidTagJson(existing));
    }

    @Test
    void compatPackRequiredTagsAreSoftenedToOptionalWhilePreservingOtherPacks() {
        ResourceLocation cookedMeats = ResourceLocation.fromNamespaceAndPath("c", "cooked_meats");
        List<TagLoader.EntryWithSource> entries = new ArrayList<>();
        entries.add(new TagLoader.EntryWithSource(
                TagEntry.element(ResourceLocation.fromNamespaceAndPath("kaleidoscope_cookery", "cooked_donkey_meat")),
                "mod/kaleidoscope_nether"
        ));
        entries.add(new TagLoader.EntryWithSource(
                TagEntry.tag(ResourceLocation.fromNamespaceAndPath("c", "foods/meat/cooked")),
                "mod/kaleidoscope_nether"
        ));
        entries.add(new TagLoader.EntryWithSource(
                TagEntry.element(ResourceLocation.fromNamespaceAndPath("minecraft", "cooked_beef")),
                "vanilla"
        ));

        Map<ResourceLocation, List<TagLoader.EntryWithSource>> map = new HashMap<>();
        map.put(cookedMeats, entries);

        int softened = TagFixHelper.softenBrokenPackEntries(map);
        assertEquals(2, softened);
        assertFalse(entries.get(0).entry().isRequired());
        assertFalse(entries.get(0).entry().isTag());
        assertEquals("kaleidoscope_cookery:cooked_donkey_meat", entries.get(0).entry().getId().toString());

        assertFalse(entries.get(1).entry().isRequired());
        assertTrue(entries.get(1).entry().isTag());
        assertEquals("c:foods/meat/cooked", entries.get(1).entry().getId().toString());

        // Vanilla entry remains untouched and required
        assertTrue(entries.get(2).entry().isRequired());
    }

    @Test
    void recipesAreRepairedOrFilteredAccurately() {
        Set<String> loadedMods = Set.of("minecraft", "bew76", "kaleidoscope_cookery", "kaleidoscope_nether", "cataclysm", "exposure_expanded");
        Set<ResourceLocation> existingItems = Set.of(
                ResourceLocation.fromNamespaceAndPath("minecraft", "iron_ingot"),
                ResourceLocation.fromNamespaceAndPath("minecraft", "gold_ingot"),
                ResourceLocation.fromNamespaceAndPath("minecraft", "stick"),
                ResourceLocation.fromNamespaceAndPath("minecraft", "bowl"),
                ResourceLocation.fromNamespaceAndPath("minecraft", "rabbit"),
                ResourceLocation.fromNamespaceAndPath("bew76", "wrench"),
                ResourceLocation.fromNamespaceAndPath("kaleidoscope_nether", "gilded_fragment"),
                ResourceLocation.fromNamespaceAndPath("kaleidoscope_nether", "gilded_barbaric_roast"),
                ResourceLocation.fromNamespaceAndPath("kaleidoscope_nether", "raw_strider_meat"),
                ResourceLocation.fromNamespaceAndPath("kaleidoscope_cookery", "raw_cut_small_meats"),
                ResourceLocation.fromNamespaceAndPath("cataclysm", "ignitium_ingot")
        );

        Map<ResourceLocation, JsonElement> recipes = new HashMap<>();

        // 1. bew76:wrench (legacy "item" field -> should be repaired to "id")
        ResourceLocation wrenchId = ResourceLocation.fromNamespaceAndPath("bew76", "wrench");
        recipes.put(wrenchId, JsonParser.parseString("""
                {
                  "type": "crafting_shaped",
                  "result": { "item": "bew76:wrench", "count": 1 }
                }
                """));

        // 2. kaleidoscope_nether:pot/gilded_barbaric_roast (missing raw_donkey_meat alternative -> should be pruned & kept)
        ResourceLocation roastId = ResourceLocation.fromNamespaceAndPath("kaleidoscope_nether", "pot/gilded_barbaric_roast");
        recipes.put(roastId, JsonParser.parseString("""
                {
                  "type": "kaleidoscope_cookery:pot",
                  "carrier": { "item": "minecraft:bowl" },
                  "ingredients": [
                    { "item": "kaleidoscope_nether:gilded_fragment" },
                    [
                      { "tag": "c:foods/raw_pork" },
                      { "item": "kaleidoscope_cookery:raw_donkey_meat" },
                      { "item": "kaleidoscope_cookery:raw_cut_small_meats" }
                    ]
                  ],
                  "result": { "id": "kaleidoscope_nether:gilded_barbaric_roast", "count": 1 }
                }
                """));

        // 3. Uninstalled delight compat recipes -> should be removed
        ResourceLocation fdRecipe = ResourceLocation.fromNamespaceAndPath("farmersdelight", "pot/modify/fried_rice");
        recipes.put(fdRecipe, JsonParser.parseString("{\"type\":\"kaleidoscope_cookery:pot\",\"result\":{\"id\":\"farmersdelight:fried_rice\"}}"));

        // 4. Unregistered exposure_expanded slide -> should be removed
        ResourceLocation slideRecipe = ResourceLocation.fromNamespaceAndPath("exposure_expanded", "instant_c64_slide");
        recipes.put(slideRecipe, JsonParser.parseString("{\"type\":\"minecraft:crafting_shaped\",\"result\":{\"id\":\"exposure_expanded:instant_c64_slide\",\"count\":3}}"));

        // 5. Unregistered cataclysm/kaleidoscope_nether result -> should be removed
        ResourceLocation cataclysmRecipe = ResourceLocation.fromNamespaceAndPath("cataclysm", "pot/magma_sweet_and_sour_pork");
        recipes.put(cataclysmRecipe, JsonParser.parseString("{\"type\":\"kaleidoscope_cookery:pot\",\"result\":{\"id\":\"kaleidoscope_nether:magma_sweet_and_sour_pork\",\"count\":1}}"));

        // 6. kaleidoscope_cookery millstone recipe referencing missing farmersdelight item -> should be removed
        ResourceLocation millstoneRecipe = ResourceLocation.fromNamespaceAndPath("kaleidoscope_cookery", "millstone/add/rice_from_rice_panicle");
        recipes.put(millstoneRecipe, JsonParser.parseString("{\"type\":\"kaleidoscope_cookery:millstone\",\"ingredient\":{\"item\":\"farmersdelight:rice_panicle\"},\"result\":{\"id\":\"farmersdelight:rice\",\"count\":1}}"));

        RecipeFixHelper.SanitizeResult result = RecipeFixHelper.sanitizeRecipes(
                recipes,
                loadedMods::contains,
                existingItems::contains
        );

        assertEquals(2, result.repairedCount());
        assertEquals(4, result.removedCount());

        // Verify bew76:wrench repaired
        assertTrue(recipes.containsKey(wrenchId));
        JsonObject wrenchResult = recipes.get(wrenchId).getAsJsonObject().getAsJsonObject("result");
        assertEquals("bew76:wrench", wrenchResult.get("id").getAsString());
        assertFalse(wrenchResult.has("item"));

        // Verify gilded_barbaric_roast repaired and kept
        assertTrue(recipes.containsKey(roastId));
        var altArray = recipes.get(roastId).getAsJsonObject().getAsJsonArray("ingredients").get(1).getAsJsonArray();
        assertEquals(2, altArray.size());

        // Verify invalid recipes removed
        assertFalse(recipes.containsKey(fdRecipe));
        assertFalse(recipes.containsKey(slideRecipe));
        assertFalse(recipes.containsKey(cataclysmRecipe));
        assertFalse(recipes.containsKey(millstoneRecipe));
    }
}
