package com.neugran.cerium.logic;

import com.neugran.cerium.config.CeriumConfig;

public final class AnvilCostPolicy {
	private AnvilCostPolicy() {
	}

	public static int applyCostCap(int cost, CeriumConfig config) {
		if (config == null || cost <= 0) {
			return cost;
		}
		int cap = config.anvilCostCap();
		if (cap <= 0) {
			return cost;
		}
		return Math.min(cost, cap);
	}

	public static int resolveTooExpensiveLimit(CeriumConfig config) {
		if (config == null) {
			return CeriumConfig.DEFAULT_TOO_EXPENSIVE_LIMIT;
		}
		if (config.disableTooExpensive()) {
			return Integer.MAX_VALUE;
		}
		return Math.max(1, config.tooExpensiveLimit());
	}
}
