package com.neugran.cerium;

import com.neugran.cerium.config.CeriumConfig;
import com.neugran.cerium.config.CeriumConfigManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CeriumConfigTest {
	@TempDir
	Path tempDir;

	@Test
	void createsDefaultConfigWhenMissing() {
		Path configPath = tempDir.resolve("cerium.json");
		CeriumConfig config = CeriumConfigManager.loadOrCreate(configPath);

		assertTrue(Files.exists(configPath));
		assertEquals(10, config.defaultMaxLevel());
		assertTrue(config.excludeSingleLevelEnchantments());
		assertTrue(config.enchantmentMaxLevels().isEmpty());
		assertEquals(39, config.anvilCostCap());
		assertTrue(config.disableTooExpensive());
		assertEquals(40, config.tooExpensiveLimit());
	}

	@Test
	void loadsAndSanitizesCustomConfig() throws IOException {
		Path configPath = tempDir.resolve("custom.json");
		String json = """
			{
			  "defaultMaxLevel": 999,
			  "excludeSingleLevelEnchantments": false,
			  "enchantmentMaxLevels": {
			    "minecraft:sharpness": 15,
			    "minecraft:fortune": 0,
			    "minecraft:efficiency": 300,
			    "  ": 5
			  },
			  "anvilCostCap": -5,
			  "disableTooExpensive": false,
			  "tooExpensiveLimit": 0
			}
			""";
		Files.writeString(configPath, json, StandardCharsets.UTF_8);

		CeriumConfig config = CeriumConfigManager.loadOrCreate(configPath);

		assertEquals(255, config.defaultMaxLevel());
		assertFalse(config.excludeSingleLevelEnchantments());
		assertEquals(
			Map.of(
				"minecraft:sharpness", 15,
				"minecraft:fortune", 1,
				"minecraft:efficiency", 255
			),
			config.enchantmentMaxLevels()
		);
		assertEquals(0, config.anvilCostCap());
		assertFalse(config.disableTooExpensive());
		assertEquals(1, config.tooExpensiveLimit());
	}

	@Test
	void fallsBackToDefaultsOnCorruptJson() throws IOException {
		Path configPath = tempDir.resolve("broken.json");
		Files.writeString(configPath, "{ not valid json", StandardCharsets.UTF_8);

		CeriumConfig config = CeriumConfigManager.loadOrCreate(configPath);

		assertEquals(CeriumConfig.DEFAULT_MAX_LEVEL, config.defaultMaxLevel());
		assertTrue(config.excludeSingleLevelEnchantments());
	}
}
