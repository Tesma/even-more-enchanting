package io.github.tesma.evenmoreenchanting;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/** Constants shared by the whole mod. Must stay free of NeoForge imports. */
public final class EvenMoreEnchanting {
    /** Must match {@code mod_id} in gradle.properties. */
    public static final String MOD_ID = "evenmoreenchanting";
    public static final Logger LOGGER = LogUtils.getLogger();

    private EvenMoreEnchanting() {}
}
