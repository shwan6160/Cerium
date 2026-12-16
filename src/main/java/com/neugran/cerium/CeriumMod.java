package com.neugran.cerium;

import com.neugran.cerium.config.CeriumConfig;
import com.neugran.cerium.config.CeriumConfigManager;
import com.neugran.cerium.content.CeriumContentManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

public final class CeriumMod implements ModInitializer {
	public static final String MOD_ID = "cerium";
	public static final Logger LOGGER = LoggerFactory.getLogger("Cerium");

	private static final CeriumContentManager CONTENT_MANAGER = new CeriumContentManager();
	private static volatile CeriumConfig config = CeriumConfig.defaults();

	@Override
	public void onInitialize() {
		reloadConfig();
		reloadContent();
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

	public static CeriumContentManager getContentManager() {
		return CONTENT_MANAGER;
	}

	public static Path getContentDir() {
		return FabricLoader.getInstance().getGameDir().resolve(MOD_ID);
	}

	public static CeriumConfig reloadConfig() {
		Path configPath = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID + ".json");
		CeriumConfig loaded = CeriumConfigManager.loadOrCreate(configPath);
		config = loaded;
		return loaded;
	}

	public static void reloadContent() {
		CONTENT_MANAGER.reload(getContentDir(), config);
	}

	public static void onServerStopping() {
		CONTENT_MANAGER.shutdown();
	}
}
