package com.neugran.cerium.content;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class CeriumContentRegistry {
	private final Map<String, FoodDefinition> foods;
	private final Map<String, DiscDefinition> discs;
	private final Map<String, PaintingDefinition> paintings;
	private final Map<String, Map<String, String>> extraLangFiles;

	public CeriumContentRegistry(
		Map<String, FoodDefinition> foods,
		Map<String, DiscDefinition> discs,
		Map<String, PaintingDefinition> paintings,
		Map<String, Map<String, String>> extraLangFiles
	) {
		this.foods = Collections.unmodifiableMap(new LinkedHashMap<>(foods));
		this.discs = Collections.unmodifiableMap(new LinkedHashMap<>(discs));
		this.paintings = Collections.unmodifiableMap(new LinkedHashMap<>(paintings));
		Map<String, Map<String, String>> copiedLang = new LinkedHashMap<>();
		for (Map.Entry<String, Map<String, String>> entry : extraLangFiles.entrySet()) {
			copiedLang.put(entry.getKey(), Collections.unmodifiableMap(new LinkedHashMap<>(entry.getValue())));
		}
		this.extraLangFiles = Collections.unmodifiableMap(copiedLang);
	}

	public static CeriumContentRegistry empty() {
		return new CeriumContentRegistry(
			Collections.emptyMap(),
			Collections.emptyMap(),
			Collections.emptyMap(),
			Collections.emptyMap()
		);
	}

	public Map<String, FoodDefinition> foods() {
		return foods;
	}

	public Map<String, DiscDefinition> discs() {
		return discs;
	}

	public Map<String, PaintingDefinition> paintings() {
		return paintings;
	}

	public Map<String, Map<String, String>> extraLangFiles() {
		return extraLangFiles;
	}

	public boolean isEmpty() {
		return foods.isEmpty() && discs.isEmpty() && paintings.isEmpty() && extraLangFiles.isEmpty();
	}

	public boolean hasResourcePackAssets() {
		if (!extraLangFiles.isEmpty() || !paintings.isEmpty()) {
			return true;
		}
		for (FoodDefinition food : foods.values()) {
			if (food.textureFile() != null || food.name().hasTranslations() || !food.lore().isEmpty()) {
				return true;
			}
		}
		for (DiscDefinition disc : discs.values()) {
			if (disc.textureFile() != null || disc.soundFile() != null
				|| disc.name().hasTranslations() || disc.description().hasTranslations() || !disc.lore().isEmpty()) {
				return true;
			}
		}
		return false;
	}

	public Set<String> allItemIds() {
		Set<String> ids = new TreeSet<>();
		ids.addAll(foods.keySet());
		ids.addAll(discs.keySet());
		ids.addAll(paintings.keySet());
		return Collections.unmodifiableSet(ids);
	}
}
