package com.neugran.cerium.logic;

import com.neugran.cerium.config.CeriumConfig;

public final class EnchantmentCapResolver {
	private EnchantmentCapResolver() {
	}

	public static int resolveMaxLevel(String enchantmentId, int originalMaxLevel, CeriumConfig config) {
		if (config == null) {
			return originalMaxLevel;
		}

		if (enchantmentId != null) {
			Integer override = config.enchantmentMaxLevels().get(enchantmentId);
			if (override != null) {
				return CeriumConfig.clampEnchantmentLevel(override);
			}
		}

		if (config.excludeSingleLevelEnchantments() && originalMaxLevel <= 1) {
			return originalMaxLevel;
		}

		return CeriumConfig.clampEnchantmentLevel(config.defaultMaxLevel());
	}
}
