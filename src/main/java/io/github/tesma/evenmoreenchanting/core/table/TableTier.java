package io.github.tesma.evenmoreenchanting.core.table;

import java.util.Locale;

/** The four enchanting tables, weakest first. The numbers are only defaults: servers can change them in the config. */
public enum TableTier {
    BASIC(1, 1, 150, false, false),
    ADVANCED(2, 255, 100, false, false),
    MASTER(3, 255, 85, false, true),
    FORBIDDEN(4, 255, 70, true, true);

    private final int maxTier;
    private final int maxLevel;
    private final int costPercent;
    private final boolean ignoresConflicts;
    private final boolean movesEnchantments;

    TableTier(int maxTier, int maxLevel, int costPercent, boolean ignoresConflicts, boolean movesEnchantments) {
        this.maxTier = maxTier;
        this.maxLevel = maxLevel;
        this.costPercent = costPercent;
        this.ignoresConflicts = ignoresConflicts;
        this.movesEnchantments = movesEnchantments;
    }

    public int defaultMaxTier() {
        return maxTier;
    }

    public int defaultMaxLevel() {
        return maxLevel;
    }

    public int defaultCostPercent() {
        return costPercent;
    }

    public boolean ignoresConflictsByDefault() {
        return ignoresConflicts;
    }

    /** Whether transfer and recovery are available. */
    public boolean movesEnchantmentsByDefault() {
        return movesEnchantments;
    }

    /** Used in config files, such as {@code basic}. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The name of the block, such as {@code basic_enchanting_table}. */
    public String blockId() {
        return id() + "_enchanting_table";
    }
}
