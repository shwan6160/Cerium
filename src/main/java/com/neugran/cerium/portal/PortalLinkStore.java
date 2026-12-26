package com.neugran.cerium.portal;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class PortalLinkStore {
	private static final Logger LOGGER = LoggerFactory.getLogger("Cerium");
	private static final Gson GSON = new GsonBuilder()
		.setPrettyPrinting()
		.disableHtmlEscaping()
		.create();

	private final Path storagePath;
	private final List<PortalPair> pairs = new ArrayList<>();

	private PortalLinkStore(Path storagePath) {
		this.storagePath = storagePath;
	}

	public static PortalLinkStore load(Path storagePath) {
		PortalLinkStore store = new PortalLinkStore(storagePath);
		if (storagePath == null || !Files.exists(storagePath)) {
			return store;
		}

		try (Reader reader = Files.newBufferedReader(storagePath, StandardCharsets.UTF_8)) {
			StoredData data = GSON.fromJson(reader, StoredData.class);
			if (data != null && data.pairs != null) {
				for (PortalPair pair : data.pairs) {
					if (pair != null && pair.isValid()) {
						store.pairs.add(pair);
					}
				}
			}
			LOGGER.info("Loaded {} Cerium portal link pair(s) from {}.", store.pairs.size(), storagePath);
		} catch (IOException | JsonParseException e) {
			LOGGER.warn("Failed to load Cerium portal links from {}; starting empty.", storagePath, e);
		}
		return store;
	}

	public synchronized Optional<PortalPair> findPair(String dimension, int x, int y, int z) {
		for (PortalPair pair : pairs) {
			if (pair.contains(dimension, x, y, z)) {
				return Optional.of(pair);
			}
		}
		return Optional.empty();
	}

	public synchronized boolean isLinked(String dimension, int x, int y, int z) {
		return findPair(dimension, x, y, z).isPresent();
	}

	public synchronized PortalPair link(PortalEndpoint a, PortalEndpoint b) {
		pairs.removeIf(existing ->
			existing.a().overlaps(a) || existing.b().overlaps(a)
				|| existing.a().overlaps(b) || existing.b().overlaps(b)
		);
		PortalPair created = new PortalPair(UUID.randomUUID().toString(), a, b);
		pairs.add(created);
		saveInternal();
		return created;
	}

	public synchronized boolean unlinkById(String idOrPrefix) {
		if (idOrPrefix == null || idOrPrefix.isBlank()) {
			return false;
		}
		String query = idOrPrefix.trim();
		List<PortalPair> matches = pairs.stream()
			.filter(pair -> pair.id().equals(query) || pair.id().startsWith(query))
			.toList();
		if (matches.size() != 1) {
			return false;
		}
		boolean removed = pairs.remove(matches.getFirst());
		if (removed) {
			saveInternal();
		}
		return removed;
	}

	public synchronized boolean unlinkAt(String dimension, int x, int y, int z) {
		boolean removed = pairs.removeIf(pair -> pair.contains(dimension, x, y, z));
		if (removed) {
			saveInternal();
		}
		return removed;
	}

	public synchronized boolean removePair(PortalPair target) {
		boolean removed = pairs.remove(target);
		if (removed) {
			saveInternal();
		}
		return removed;
	}

	public synchronized List<PortalPair> listPairs() {
		return Collections.unmodifiableList(new ArrayList<>(pairs));
	}

	public synchronized void save() {
		saveInternal();
	}

	private void saveInternal() {
		if (storagePath == null) {
			return;
		}
		try {
			Path parent = storagePath.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			StoredData data = new StoredData();
			data.pairs = new ArrayList<>(pairs);
			try (Writer writer = Files.newBufferedWriter(storagePath, StandardCharsets.UTF_8)) {
				GSON.toJson(data, writer);
			}
		} catch (IOException e) {
			LOGGER.warn("Failed to save Cerium portal links to {}.", storagePath, e);
		}
	}

	private static final class StoredData {
		List<PortalPair> pairs = new ArrayList<>();
	}
}
