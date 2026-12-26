package com.neugran.cerium;

import com.neugran.cerium.config.CeriumConfig;
import com.neugran.cerium.config.CeriumConfigManager;
import com.neugran.cerium.content.CeriumContentManager;
import com.neugran.cerium.portal.PortalLinkStore;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;

public final class CeriumMod implements ModInitializer {
	public static final String MOD_ID = "cerium";
	public static final Logger LOGGER = LoggerFactory.getLogger("Cerium");

	private static final CeriumContentManager CONTENT_MANAGER = new CeriumContentManager();
	private static final Map<MinecraftServer, PortalLinkStore> PORTAL_STORES =
		Collections.synchronizedMap(new IdentityHashMap<>());
	private static volatile CeriumConfig config = CeriumConfig.defaults();

	@Override
	public void onInitialize() {
		reloadConfig();
		reloadContent();
		LOGGER.info(
			"Cerium initialized (defaultMaxLevel={}, excludeSingleLevel={}, overrides={}, anvilCostCap={}, disableTooExpensive={}, tooExpensiveLimit={}, portalLinking={}[players={}, vehicles={}, other={}])",
			config.defaultMaxLevel(),
			config.excludeSingleLevelEnchantments(),
			config.enchantmentMaxLevels().size(),
			config.anvilCostCap(),
			config.disableTooExpensive(),
			config.tooExpensiveLimit(),
			config.portalLinking().enabled(),
			config.portalLinking().applyToPlayers(),
			config.portalLinking().applyToVehicles(),
			config.portalLinking().applyToOtherEntities()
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

	public static PortalLinkStore getPortalStore(MinecraftServer server) {
		synchronized (PORTAL_STORES) {
			return PORTAL_STORES.computeIfAbsent(server, s -> {
				Path path = s.getWorldPath(LevelResource.DATA).resolve("cerium_portals.json");
				return PortalLinkStore.load(path);
			});
		}
	}

	public static void onServerStopping(MinecraftServer server) {
		PortalLinkStore store;
		synchronized (PORTAL_STORES) {
			store = PORTAL_STORES.remove(server);
		}
		if (store != null) {
			store.save();
		}
		CONTENT_MANAGER.shutdown();
	}
}
