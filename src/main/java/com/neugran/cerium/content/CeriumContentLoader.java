package com.neugran.cerium.content;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class CeriumContentLoader {
	private static final Logger LOGGER = LoggerFactory.getLogger("Cerium");
	private static final Pattern VALID_ID = Pattern.compile("^[a-z0-9_.-]+$");

	private CeriumContentLoader() {
	}

	public static CeriumContentRegistry load(Path ceriumDir) {
		Path foodsDir = ceriumDir.resolve("foods");
		Path discsDir = ceriumDir.resolve("discs");
		Path langDir = ceriumDir.resolve("lang");

		ensureDirectory(foodsDir);
		ensureDirectory(discsDir);
		ensureDirectory(langDir);

		Map<String, FoodDefinition> foods = loadFoods(foodsDir);
		Map<String, DiscDefinition> discs = loadDiscs(discsDir);
		Map<String, Map<String, String>> extraLang = loadExtraLang(langDir);

		return new CeriumContentRegistry(foods, discs, extraLang);
	}

	private static void ensureDirectory(Path dir) {
		try {
			Files.createDirectories(dir);
		} catch (IOException e) {
			LOGGER.warn("Failed to create Cerium content directory {}.", dir, e);
		}
	}

	private static Map<String, FoodDefinition> loadFoods(Path foodsDir) {
		Map<String, FoodDefinition> result = new LinkedHashMap<>();
		for (Path file : listJsonFiles(foodsDir)) {
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				JsonElement parsed = JsonParser.parseReader(reader);
				if (!parsed.isJsonObject()) {
					LOGGER.warn("Ignoring non-object food definition {}.", file);
					continue;
				}
				FoodDefinition def = parseFood(parsed.getAsJsonObject(), file, foodsDir);
				if (def != null) {
					result.put(def.id(), def);
				}
			} catch (IOException | JsonParseException e) {
				LOGGER.warn("Failed to load food definition {}.", file, e);
			}
		}
		return result;
	}

	private static Map<String, DiscDefinition> loadDiscs(Path discsDir) {
		Map<String, DiscDefinition> result = new LinkedHashMap<>();
		for (Path file : listJsonFiles(discsDir)) {
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				JsonElement parsed = JsonParser.parseReader(reader);
				if (!parsed.isJsonObject()) {
					LOGGER.warn("Ignoring non-object disc definition {}.", file);
					continue;
				}
				DiscDefinition def = parseDisc(parsed.getAsJsonObject(), file, discsDir);
				if (def != null) {
					result.put(def.id(), def);
				}
			} catch (IOException | JsonParseException e) {
				LOGGER.warn("Failed to load disc definition {}.", file, e);
			}
		}
		return result;
	}

	private static Map<String, Map<String, String>> loadExtraLang(Path langDir) {
		Map<String, Map<String, String>> result = new LinkedHashMap<>();
		for (Path file : listJsonFiles(langDir)) {
			String locale = stripExtension(file.getFileName().toString()).toLowerCase(Locale.ROOT);
			if (!VALID_ID.matcher(locale).matches()) {
				LOGGER.warn("Ignoring invalid locale file name {}.", file);
				continue;
			}
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				JsonElement parsed = JsonParser.parseReader(reader);
				if (!parsed.isJsonObject()) {
					continue;
				}
				Map<String, String> entries = new LinkedHashMap<>();
				for (Map.Entry<String, JsonElement> entry : parsed.getAsJsonObject().entrySet()) {
					if (entry.getValue() != null && entry.getValue().isJsonPrimitive()) {
						entries.put(entry.getKey(), entry.getValue().getAsString());
					}
				}
				if (!entries.isEmpty()) {
					result.put(locale, entries);
				}
			} catch (IOException | JsonParseException e) {
				LOGGER.warn("Failed to load language file {}.", file, e);
			}
		}
		return result;
	}

	private static FoodDefinition parseFood(JsonObject obj, Path file, Path baseDir) {
		String id = resolveId(obj, file);
		if (id == null) {
			return null;
		}
		LocalizedText name = LocalizedText.parse(obj.get("name"), id);
		LocalizedLore lore = LocalizedLore.parse(obj.get("lore"));
		String baseItem = getString(obj, "baseItem", "minecraft:bread");
		Path textureFile = resolveAsset(baseDir, getString(obj, "texture", ""));
		int nutrition = Math.max(0, getInt(obj, "nutrition", 4));
		float saturation = Math.max(0.0f, getFloat(obj, "saturation", 2.4f));
		float consumeSeconds = Math.max(0.1f, getFloat(obj, "consumeSeconds", 1.6f));
		boolean canAlwaysEat = getBoolean(obj, "canAlwaysEat", false);
		String animation = getString(obj, "animation", "eat");
		String remainder = getString(obj, "remainder", "");
		List<FoodDefinition.StatusEffectSpec> effects = parseEffects(obj.get("effects"));
		RecipeSpec recipe = parseRecipe(obj.get("recipe"), "misc");

		return new FoodDefinition(
			id,
			name,
			lore,
			baseItem,
			textureFile,
			nutrition,
			saturation,
			consumeSeconds,
			canAlwaysEat,
			animation,
			remainder,
			effects,
			recipe
		);
	}

	private static DiscDefinition parseDisc(JsonObject obj, Path file, Path baseDir) {
		String id = resolveId(obj, file);
		if (id == null) {
			return null;
		}
		LocalizedText name = LocalizedText.parse(obj.get("name"), "Music Disc");
		LocalizedText description = LocalizedText.parse(obj.get("description"), name.fallback());
		LocalizedLore lore = LocalizedLore.parse(obj.get("lore"));
		String baseItem = getString(obj, "baseItem", "minecraft:music_disc_13");
		Path textureFile = resolveAsset(baseDir, getString(obj, "texture", ""));
		Path soundFile = resolveAsset(baseDir, getString(obj, "sound", ""));
		float lengthSeconds = Math.max(1.0f, getFloat(obj, "lengthSeconds", 180.0f));
		int comparatorOutput = Math.clamp(getInt(obj, "comparatorOutput", 15), 1, 15);
		String rarity = getString(obj, "rarity", "rare").toLowerCase(Locale.ROOT);
		RecipeSpec recipe = parseRecipe(obj.get("recipe"), "misc");

		return new DiscDefinition(
			id,
			name,
			description,
			lore,
			baseItem,
			textureFile,
			soundFile,
			lengthSeconds,
			comparatorOutput,
			rarity,
			recipe
		);
	}

	private static List<FoodDefinition.StatusEffectSpec> parseEffects(JsonElement element) {
		if (element == null || !element.isJsonArray()) {
			return Collections.emptyList();
		}
		List<FoodDefinition.StatusEffectSpec> list = new ArrayList<>();
		for (JsonElement item : element.getAsJsonArray()) {
			if (!item.isJsonObject()) {
				continue;
			}
			JsonObject obj = item.getAsJsonObject();
			String id = getString(obj, "id", "");
			if (id.isEmpty()) {
				continue;
			}
			int duration = Math.max(1, getInt(obj, "duration", 100));
			int amplifier = Math.max(0, getInt(obj, "amplifier", 0));
			float probability = Math.clamp(getFloat(obj, "probability", 1.0f), 0.0f, 1.0f);
			list.add(new FoodDefinition.StatusEffectSpec(id, duration, amplifier, probability));
		}
		return Collections.unmodifiableList(list);
	}

	private static RecipeSpec parseRecipe(JsonElement element, String defaultCategory) {
		if (element == null || !element.isJsonObject()) {
			return null;
		}
		JsonObject obj = element.getAsJsonObject();
		String type = getString(obj, "type", "shapeless");
		List<String> pattern = new ArrayList<>();
		if (obj.has("pattern") && obj.get("pattern").isJsonArray()) {
			for (JsonElement row : obj.getAsJsonArray("pattern")) {
				if (row.isJsonPrimitive()) {
					pattern.add(row.getAsString());
				}
			}
		}
		Map<String, String> key = new LinkedHashMap<>();
		if (obj.has("key") && obj.get("key").isJsonObject()) {
			for (Map.Entry<String, JsonElement> entry : obj.getAsJsonObject("key").entrySet()) {
				if (entry.getValue().isJsonPrimitive()) {
					key.put(entry.getKey(), entry.getValue().getAsString());
				}
			}
		}
		List<String> ingredients = new ArrayList<>();
		if (obj.has("ingredients") && obj.get("ingredients").isJsonArray()) {
			for (JsonElement ing : obj.getAsJsonArray("ingredients")) {
				if (ing.isJsonPrimitive()) {
					ingredients.add(ing.getAsString());
				}
			}
		}
		int count = Math.clamp(getInt(obj, "count", 1), 1, 64);
		String category = getString(obj, "category", defaultCategory);
		String group = getString(obj, "group", "");

		RecipeSpec spec = new RecipeSpec(
			type,
			Collections.unmodifiableList(pattern),
			Collections.unmodifiableMap(key),
			Collections.unmodifiableList(ingredients),
			count,
			category,
			group
		);
		if (spec.isShaped() && (pattern.isEmpty() || key.isEmpty())) {
			return null;
		}
		if (spec.isShapeless() && ingredients.isEmpty()) {
			return null;
		}
		if (!spec.isShaped() && !spec.isShapeless()) {
			return null;
		}
		return spec;
	}

	private static String resolveId(JsonObject obj, Path file) {
		String raw = getString(obj, "id", stripExtension(file.getFileName().toString()));
		String normalized = raw.trim().toLowerCase(Locale.ROOT);
		if (!VALID_ID.matcher(normalized).matches()) {
			LOGGER.warn("Ignoring Cerium content {} with invalid id '{}'.", file, raw);
			return null;
		}
		return normalized;
	}

	private static Path resolveAsset(Path baseDir, String relativePath) {
		if (relativePath == null || relativePath.isBlank()) {
			return null;
		}
		Path normalizedBase = baseDir.toAbsolutePath().normalize();
		Path resolved = normalizedBase.resolve(relativePath.trim()).normalize();
		if (!resolved.startsWith(normalizedBase)) {
			LOGGER.warn("Ignoring asset path '{}' outside {}.", relativePath, baseDir);
			return null;
		}
		if (!Files.isRegularFile(resolved)) {
			LOGGER.warn("Missing Cerium asset file: {}", resolved);
			return null;
		}
		return resolved;
	}

	private static List<Path> listJsonFiles(Path dir) {
		if (!Files.isDirectory(dir)) {
			return Collections.emptyList();
		}
		try (Stream<Path> stream = Files.list(dir)) {
			return stream
				.filter(Files::isRegularFile)
				.filter(path -> path.getFileName().toString().endsWith(".json"))
				.sorted(Comparator.comparing(path -> path.getFileName().toString()))
				.toList();
		} catch (IOException e) {
			LOGGER.warn("Failed to list JSON files in {}.", dir, e);
			return Collections.emptyList();
		}
	}

	private static String stripExtension(String filename) {
		int idx = filename.lastIndexOf('.');
		return idx > 0 ? filename.substring(0, idx) : filename;
	}

	private static String getString(JsonObject obj, String key, String def) {
		JsonElement el = obj.get(key);
		return (el != null && el.isJsonPrimitive()) ? el.getAsString() : def;
	}

	private static int getInt(JsonObject obj, String key, int def) {
		JsonElement el = obj.get(key);
		return (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) ? el.getAsInt() : def;
	}

	private static float getFloat(JsonObject obj, String key, float def) {
		JsonElement el = obj.get(key);
		return (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isNumber()) ? el.getAsFloat() : def;
	}

	private static boolean getBoolean(JsonObject obj, String key, boolean def) {
		JsonElement el = obj.get(key);
		return (el != null && el.isJsonPrimitive() && el.getAsJsonPrimitive().isBoolean()) ? el.getAsBoolean() : def;
	}
}
