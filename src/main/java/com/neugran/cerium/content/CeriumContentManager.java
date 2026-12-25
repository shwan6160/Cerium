package com.neugran.cerium.content;

import com.neugran.cerium.config.CeriumConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Map;

public final class CeriumContentManager {
	private static final Logger LOGGER = LoggerFactory.getLogger("Cerium");

	private final CeriumHttpPackServer httpServer = new CeriumHttpPackServer();

	private volatile CeriumContentRegistry registry = CeriumContentRegistry.empty();
	private volatile Map<String, byte[]> serverDataEntries = Collections.emptyMap();
	private volatile Map<String, byte[]> clientAssetEntries = Collections.emptyMap();
	private volatile CeriumPackGenerator.BuiltResourcePack builtResourcePack;

	public synchronized void reload(Path ceriumDir, CeriumConfig config) {
		CeriumContentRegistry loaded = CeriumContentLoader.load(ceriumDir);
		this.registry = loaded;
		this.serverDataEntries = CeriumPackGenerator.buildServerDataEntries(loaded);

		try {
			Map<String, byte[]> assets = CeriumPackGenerator.buildClientAssetEntries(loaded);
			this.clientAssetEntries = assets;

			CeriumConfig.ResourcePackConfig rpConfig = config.resourcePack();
			if (rpConfig.enabled() && !assets.isEmpty()) {
				Path zipPath = ceriumDir.resolve("generated").resolve("cerium-resourcepack.zip");
				CeriumPackGenerator.BuiltResourcePack built = CeriumPackGenerator.buildResourcePackZip(assets, zipPath);
				this.builtResourcePack = built;

				if (rpConfig.embeddedHttp().enabled()) {
					httpServer.startOrUpdate(rpConfig.embeddedHttp().bindHost(), rpConfig.embeddedHttp().port(), built);
				} else {
					httpServer.stop();
				}
			} else {
				this.builtResourcePack = null;
				httpServer.stop();
			}
		} catch (IOException e) {
			LOGGER.error("Failed to build Cerium resource pack from {}.", ceriumDir, e);
			this.clientAssetEntries = Collections.emptyMap();
			this.builtResourcePack = null;
			httpServer.stop();
		}

		LOGGER.info(
			"Cerium content loaded from {} (foods={}, discs={}, paintings={}, serverDataFiles={}, resourcePackReady={})",
			ceriumDir,
			loaded.foods().size(),
			loaded.discs().size(),
			loaded.paintings().size(),
			serverDataEntries.size(),
			builtResourcePack != null
		);
	}

	public synchronized void shutdown() {
		httpServer.stop();
	}

	public CeriumContentRegistry registry() {
		return registry;
	}

	public Map<String, byte[]> serverDataEntries() {
		return serverDataEntries;
	}

	public Map<String, byte[]> clientAssetEntries() {
		return clientAssetEntries;
	}

	public CeriumPackGenerator.BuiltResourcePack builtResourcePack() {
		return builtResourcePack;
	}
}
