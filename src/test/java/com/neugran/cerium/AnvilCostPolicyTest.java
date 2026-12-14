package com.neugran.cerium;

import com.neugran.cerium.config.CeriumConfig;
import com.neugran.cerium.logic.AnvilCostPolicy;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AnvilCostPolicyTest {
	@Test
	void appliesAnvilCostCapWhenEnabled() {
		CeriumConfig config = CeriumConfig.defaults(); // anvilCostCap = 39

		assertEquals(0, AnvilCostPolicy.applyCostCap(0, config));
		assertEquals(15, AnvilCostPolicy.applyCostCap(15, config));
		assertEquals(39, AnvilCostPolicy.applyCostCap(39, config));
		assertEquals(39, AnvilCostPolicy.applyCostCap(65, config));
	}

	@Test
	void leavesCostUncappedWhenCapIsZero() {
		CeriumConfig config = new CeriumConfig(10, true, Map.of(), 0, true, 40);

		assertEquals(85, AnvilCostPolicy.applyCostCap(85, config));
	}

	@Test
	void resolvesTooExpensiveLimitBasedOnConfig() {
		CeriumConfig disabled = new CeriumConfig(10, true, Map.of(), 39, true, 40);
		CeriumConfig customLimit = new CeriumConfig(10, true, Map.of(), 0, false, 60);

		assertEquals(Integer.MAX_VALUE, AnvilCostPolicy.resolveTooExpensiveLimit(disabled));
		assertEquals(60, AnvilCostPolicy.resolveTooExpensiveLimit(customLimit));
	}
}
