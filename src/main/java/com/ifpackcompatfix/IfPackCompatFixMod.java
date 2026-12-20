package com.ifpackcompatfix;

import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(IfPackCompatFixMod.MOD_ID)
public final class IfPackCompatFixMod {
    public static final String MOD_ID = "if_pack_compat_fix";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public IfPackCompatFixMod() {
        LOGGER.info("[{}] Loaded compat fixes: tags/recipes sanitizer, EMI Loot RegistryOps safe codec.", MOD_ID);
    }
}
