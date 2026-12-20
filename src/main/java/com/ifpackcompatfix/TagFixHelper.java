package com.ifpackcompatfix;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagLoader;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Repairs empty tag JSON files and softens non-optional cross-mod tag entries
 * from known compat/addon packs so missing optional mods do not invalidate entire tags.
 */
public final class TagFixHelper {
    private static final Set<String> LENIENT_TAG_SOURCES = Set.of(
            "mod/kaleidoscope_compat",
            "mod/kaleidoscope_cookery",
            "mod/kaleidoscope_nether",
            "mod/kaleidoscope_end"
    );

    private TagFixHelper() {
    }

    /**
     * Converts null/JsonNull (produced by 0-byte tag JSON files such as
     * kaleidoscope_compat's sickle_breakable_*.json) into an empty tag object {"values": []}.
     */
    public static JsonElement ensureValidTagJson(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            JsonObject emptyTag = new JsonObject();
            emptyTag.add("values", new JsonArray());
            return emptyTag;
        }
        return element;
    }

    /**
     * Converts required TagEntry entries coming from known compat/addon packs into optional entries.
     * Existing elements/tags are still added identically; only missing references are skipped
     * instead of failing the entire tag (e.g. c:cooked_meats, c:foods/meat, carryon:block_blacklist).
     */
    public static int softenBrokenPackEntries(Map<ResourceLocation, List<TagLoader.EntryWithSource>> tags) {
        if (tags == null || tags.isEmpty()) {
            return 0;
        }
        int softened = 0;
        for (List<TagLoader.EntryWithSource> entries : tags.values()) {
            if (entries == null || entries.isEmpty()) {
                continue;
            }
            for (int i = 0; i < entries.size(); i++) {
                TagLoader.EntryWithSource ews = entries.get(i);
                if (ews == null || !LENIENT_TAG_SOURCES.contains(ews.source())) {
                    continue;
                }
                TagEntry entry = ews.entry();
                if (entry != null && entry.isRequired()) {
                    TagEntry optional = entry.isTag()
                            ? TagEntry.optionalTag(entry.getId())
                            : TagEntry.optionalElement(entry.getId());
                    entries.set(i, new TagLoader.EntryWithSource(optional, ews.source(), ews.remove()));
                    softened++;
                }
            }
        }
        return softened;
    }
}
