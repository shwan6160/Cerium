package com.neugran.cerium.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class CeriumConfigManager {
	private static final Logger LOGGER = LoggerFactory.getLogger("Cerium");
	private static final Gson GSON = new GsonBuilder()
		.setPrettyPrinting()
		.disableHtmlEscaping()
		.create();

	private CeriumConfigManager() {
	}

	public static CeriumConfig loadOrCreate(Path configPath) {
		if (!Files.exists(configPath)) {
			CeriumConfig defaults = CeriumConfig.defaults();
			save(configPath, defaults);
			return defaults;
		}

		try {
			String rawJson = Files.readString(configPath, StandardCharsets.UTF_8);
			JsonElement rawElement = JsonParser.parseString(rawJson);
			if (rawElement == null || !rawElement.isJsonObject()) {
				LOGGER.warn("Cerium config at {} was empty; using defaults.", configPath);
				return CeriumConfig.defaults();
			}

			CeriumConfig parsed = GSON.fromJson(rawElement, CeriumConfig.class);
			if (parsed == null) {
				LOGGER.warn("Cerium config at {} was empty; using defaults.", configPath);
				return CeriumConfig.defaults();
			}

			CeriumConfig sanitized = parsed.sanitized();
			JsonElement sanitizedElement = GSON.toJsonTree(sanitized);
			if (!rawElement.equals(sanitizedElement)) {
				save(configPath, sanitized);
				LOGGER.info("Updated Cerium config at {} to include latest schema fields.", configPath);
			}
			return sanitized;
		} catch (IOException | JsonParseException e) {
			LOGGER.warn("Failed to read Cerium config at {}; falling back to defaults.", configPath, e);
			return CeriumConfig.defaults();
		}
	}

	public static void save(Path configPath, CeriumConfig config) {
		try {
			Path parent = configPath.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			try (Writer writer = Files.newBufferedWriter(configPath, StandardCharsets.UTF_8)) {
				GSON.toJson(config.sanitized(), writer);
			}
		} catch (IOException e) {
			LOGGER.warn("Failed to save Cerium config to {}.", configPath, e);
		}
	}
}
