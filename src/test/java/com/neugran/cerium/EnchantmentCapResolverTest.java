package com.neugran.cerium;

import com.neugran.cerium.config.CeriumConfig;
import com.neugran.cerium.logic.EnchantmentCapResolver;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EnchantmentCapResolverTest {
	@Test
	void expandsMultiLevelEnchantmentsToDefaultMaxLevel() {
		CeriumConfig config = CeriumConfig.defaults();

		assertEquals(10, EnchantmentCapResolver.resolveMaxLevel("minecraft:sharpness", 5, config));
		assertEquals(10, EnchantmentCapResolver.resolveMaxLevel("minecraft:unbreaking", 3, config));
		assertEquals(10, EnchantmentCapResolver.resolveMaxLevel("minecraft:fire_aspect", 2, config));
	}

	@Test
	void excludesSingleLevelEnchantmentsByDefault() {
		CeriumConfig config = CeriumConfig.defaults();

		assertEquals(1, EnchantmentCapResolver.resolveMaxLevel("minecraft:mending", 1, config));
		assertEquals(1, EnchantmentCapResolver.resolveMaxLevel("minecraft:silk_touch", 1, config));
		assertEquals(1, EnchantmentCapResolver.resolveMaxLevel("minecraft:infinity", 1, config));
	}

	@Test
	void includesSingleLevelEnchantmentsWhenExclusionDisabled() {
		CeriumConfig config = new CeriumConfig(10, false, Map.of(), 39, true, 40);

		assertEquals(10, EnchantmentCapResolver.resolveMaxLevel("minecraft:mending", 1, config));
	}

	@Test
	void perEnchantmentOverridesTakePrecedence() {
		CeriumConfig config = new CeriumConfig(
			10,
			true,
			Map.of(
				"minecraft:sharpness", 15,
				"minecraft:fortune", 6,
				"minecraft:mending", 3
			),
			39,
			true,
			40
		);

		assertEquals(15, EnchantmentCapResolver.resolveMaxLevel("minecraft:sharpness", 5, config));
		assertEquals(6, EnchantmentCapResolver.resolveMaxLevel("minecraft:fortune", 3, config));
		assertEquals(3, EnchantmentCapResolver.resolveMaxLevel("minecraft:mending", 1, config));
		assertEquals(1, EnchantmentCapResolver.resolveMaxLevel("minecraft:silk_touch", 1, config));
		assertEquals(10, EnchantmentCapResolver.resolveMaxLevel("minecraft:efficiency", 5, config));
	}
}
