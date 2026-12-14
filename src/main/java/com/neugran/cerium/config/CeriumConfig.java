package com.neugran.cerium.config;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class CeriumConfig {
	public static final int MIN_ENCHANTMENT_LEVEL = 1;
	public static final int MAX_ENCHANTMENT_LEVEL = 255;
	public static final int DEFAULT_MAX_LEVEL = 10;
	public static final int DEFAULT_ANVIL_COST_CAP = 39;
	public static final int DEFAULT_TOO_EXPENSIVE_LIMIT = 40;

	private int defaultMaxLevel;
	private boolean excludeSingleLevelEnchantments;
	private Map<String, Integer> enchantmentMaxLevels;
	private int anvilCostCap;
	private boolean disableTooExpensive;
	private int tooExpensiveLimit;

	public CeriumConfig() {
		this(
			DEFAULT_MAX_LEVEL,
			true,
			new LinkedHashMap<>(),
			DEFAULT_ANVIL_COST_CAP,
			true,
			DEFAULT_TOO_EXPENSIVE_LIMIT
		);
	}

	public CeriumConfig(
		int defaultMaxLevel,
		boolean excludeSingleLevelEnchantments,
		Map<String, Integer> enchantmentMaxLevels,
		int anvilCostCap,
		boolean disableTooExpensive,
		int tooExpensiveLimit
	) {
		this.defaultMaxLevel = clampEnchantmentLevel(defaultMaxLevel);
		this.excludeSingleLevelEnchantments = excludeSingleLevelEnchantments;
		this.enchantmentMaxLevels = sanitizeOverrides(enchantmentMaxLevels);
		this.anvilCostCap = Math.max(0, anvilCostCap);
		this.disableTooExpensive = disableTooExpensive;
		this.tooExpensiveLimit = Math.max(1, tooExpensiveLimit);
	}

	public static CeriumConfig defaults() {
		return new CeriumConfig();
	}

	public CeriumConfig sanitized() {
		return new CeriumConfig(
			this.defaultMaxLevel,
			this.excludeSingleLevelEnchantments,
			this.enchantmentMaxLevels,
			this.anvilCostCap,
			this.disableTooExpensive,
			this.tooExpensiveLimit
		);
	}

	public static int clampEnchantmentLevel(int level) {
		return Math.clamp(level, MIN_ENCHANTMENT_LEVEL, MAX_ENCHANTMENT_LEVEL);
	}

	private static Map<String, Integer> sanitizeOverrides(Map<String, Integer> raw) {
		if (raw == null || raw.isEmpty()) {
			return Collections.emptyMap();
		}
		Map<String, Integer> clean = new LinkedHashMap<>();
		for (Map.Entry<String, Integer> entry : raw.entrySet()) {
			String key = entry.getKey();
			Integer value = entry.getValue();
			if (key == null || value == null) {
				continue;
			}
			String trimmed = key.trim();
			if (trimmed.isEmpty()) {
				continue;
			}
			clean.put(trimmed, clampEnchantmentLevel(value));
		}
		return Collections.unmodifiableMap(clean);
	}

	public int defaultMaxLevel() {
		return defaultMaxLevel;
	}

	public boolean excludeSingleLevelEnchantments() {
		return excludeSingleLevelEnchantments;
	}

	public Map<String, Integer> enchantmentMaxLevels() {
		return enchantmentMaxLevels;
	}

	public int anvilCostCap() {
		return anvilCostCap;
	}

	public boolean disableTooExpensive() {
		return disableTooExpensive;
	}

	public int tooExpensiveLimit() {
		return tooExpensiveLimit;
	}
}
