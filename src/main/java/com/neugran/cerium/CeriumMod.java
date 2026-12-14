package com.neugran.cerium;

import com.neugran.cerium.config.CeriumConfig;
import com.neugran.cerium.config.CeriumConfigManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

public final class CeriumMod implements ModInitializer {
	public static final String MOD_ID = "cerium";
	public static final Logger LOGGER = LoggerFactory.getLogger("Cerium");

	private static volatile CeriumConfig config = CeriumConfig.defaults();

	@Override
	public void onInitialize() {
		reloadConfig();
		LOGGER.info(
			"Cerium initialized (defaultMaxLevel={}, excludeSingleLevel={}, overrides={}, anvilCostCap={}, disableTooExpensive={}, tooExpensiveLimit={})",
			config.defaultMaxLevel(),
			config.excludeSingleLevelEnchantments(),
			config.enchantmentMaxLevels().size(),
			config.anvilCostCap(),
			config.disableTooExpensive(),
			config.tooExpensiveLimit()
		);
	}

	public static CeriumConfig getConfig() {
		return config;
	}

	public static CeriumConfig reloadConfig() {
		Path configPath = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID + ".json");
		CeriumConfig loaded = CeriumConfigManager.loadOrCreate(configPath);
		config = loaded;
		return loaded;
	}
}
