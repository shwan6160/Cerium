package com.neugran.cerium.content;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class CeriumContentLoader {
	private static final Logger LOGGER = LoggerFactory.getLogger("Cerium");
	private static final Pattern VALID_ID = Pattern.compile("^[a-z0-9_.-]+$");
	private static final Pattern PAINTING_SIZE_SUFFIX = Pattern.compile("^(.+?)_([0-9]+)[xX]([0-9]+)$");

	private CeriumContentLoader() {
	}

	public static CeriumContentRegistry load(Path ceriumDir) {
		Path foodsDir = ceriumDir.resolve("foods");
		Path discsDir = ceriumDir.resolve("discs");
		Path paintingsDir = ceriumDir.resolve("paintings");
		Path langDir = ceriumDir.resolve("lang");

		ensureDirectory(foodsDir);
		ensureDirectory(discsDir);
		ensureDirectory(paintingsDir);
		ensureDirectory(langDir);

		Map<String, FoodDefinition> foods = loadFoods(foodsDir);
		Map<String, DiscDefinition> discs = loadDiscs(discsDir);
		Map<String, PaintingDefinition> paintings = loadPaintings(paintingsDir);
		Map<String, Map<String, String>> extraLang = loadExtraLang(langDir);

		return new CeriumContentRegistry(foods, discs, paintings, extraLang);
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

	private static Map<String, PaintingDefinition> loadPaintings(Path paintingsDir) {
		Map<String, PaintingDefinition> result = new LinkedHashMap<>();
		Set<Path> claimedImages = new HashSet<>();

		// 1. Explicit JSON definitions in cerium/paintings/*.json
		for (Path file : listJsonFiles(paintingsDir)) {
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				JsonElement parsed = JsonParser.parseReader(reader);
				if (!parsed.isJsonObject()) {
					LOGGER.warn("Ignoring non-object painting definition {}.", file);
					continue;
				}
				PaintingDefinition def = parsePaintingJson(parsed.getAsJsonObject(), file, paintingsDir);
				if (def != null) {
					result.put(def.id(), def);
					claimedImages.add(def.imageFile().toAbsolutePath().normalize());
				}
			} catch (IOException | JsonParseException e) {
				LOGGER.warn("Failed to load painting definition {}.", file, e);
			}
		}

		// 2. Drop-in image files (*.png, *.jpg, *.jpeg) without a JSON file
		for (Path imageFile : listImageFiles(paintingsDir)) {
			Path normalized = imageFile.toAbsolutePath().normalize();
			if (claimedImages.contains(normalized)) {
				continue;
			}
			PaintingDefinition def = parseDropInPainting(imageFile);
			if (def != null) {
				if (result.containsKey(def.id())) {
					LOGGER.warn("Skipping drop-in painting {} because id '{}' is already defined.", imageFile, def.id());
					continue;
				}
				result.put(def.id(), def);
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

	private static PaintingDefinition parsePaintingJson(JsonObject obj, Path file, Path baseDir) {
		String id = resolveId(obj, file);
		if (id == null) {
			return null;
		}

		String imageName = getString(obj, "image", "");
		if (imageName.isBlank()) {
			imageName = getString(obj, "texture", "");
		}
		Path imageFile = resolveAsset(baseDir, imageName);
		if (imageFile == null) {
			// Fallback to <id>.png / <id>.jpg next to the JSON file
			imageFile = resolveFirstExistingImage(baseDir, id);
		}
		if (imageFile == null) {
			LOGGER.warn("Skipping painting definition {} because no image file was found.", file);
			return null;
		}

		int[] inferred = inferPaintingSize(imageFile);
		int width = Math.clamp(getInt(obj, "width", inferred[0]), PaintingDefinition.MIN_SIZE, PaintingDefinition.MAX_SIZE);
		int height = Math.clamp(getInt(obj, "height", inferred[1]), PaintingDefinition.MIN_SIZE, PaintingDefinition.MAX_SIZE);
		LocalizedText title = LocalizedText.parse(obj.get("title"), humanizeId(id));
		LocalizedText author = obj.has("author") && !obj.get("author").isJsonNull()
			? LocalizedText.parse(obj.get("author"), "")
			: null;
		if (author != null && author.fallback().isBlank() && !author.hasTranslations()) {
			author = null;
		}
		boolean placeable = getBoolean(obj, "placeable", true);
		RecipeSpec recipe = parseRecipe(obj.get("recipe"), "misc");

		return new PaintingDefinition(id, title, author, imageFile, width, height, placeable, recipe);
	}

	private static PaintingDefinition parseDropInPainting(Path imageFile) {
		String rawStem = stripExtension(imageFile.getFileName().toString()).trim();
		String idSource = rawStem;
		int width;
		int height;

		Matcher matcher = PAINTING_SIZE_SUFFIX.matcher(rawStem);
		if (matcher.matches()) {
			idSource = matcher.group(1);
			width = Math.clamp(Integer.parseInt(matcher.group(2)), PaintingDefinition.MIN_SIZE, PaintingDefinition.MAX_SIZE);
			height = Math.clamp(Integer.parseInt(matcher.group(3)), PaintingDefinition.MIN_SIZE, PaintingDefinition.MAX_SIZE);
		} else {
			int[] inferred = inferPaintingSize(imageFile);
			width = inferred[0];
			height = inferred[1];
		}

		String id = sanitizeId(idSource);
		if (id == null) {
			LOGGER.warn("Ignoring drop-in painting {} with unusable filename.", imageFile);
			return null;
		}

		LocalizedText title = LocalizedText.parse(null, humanizeId(id));
		return new PaintingDefinition(id, title, null, imageFile, width, height, true, null);
	}

	public static int[] inferPaintingSizeFromPixels(int pixelWidth, int pixelHeight) {
		if (pixelWidth <= 0 || pixelHeight <= 0) {
			return new int[]{1, 1};
		}
		if (pixelWidth % 16 == 0 && pixelHeight % 16 == 0) {
			int blocksW = pixelWidth / 16;
			int blocksH = pixelHeight / 16;
			if (blocksW >= 1 && blocksW <= PaintingDefinition.MAX_SIZE
				&& blocksH >= 1 && blocksH <= PaintingDefinition.MAX_SIZE) {
				return new int[]{blocksW, blocksH};
			}
		}

		double targetRatio = (double) pixelWidth / (double) pixelHeight;
		int bestW = 1;
		int bestH = 1;
		double bestError = Double.MAX_VALUE;
		for (int w = 1; w <= 4; w++) {
			for (int h = 1; h <= 4; h++) {
				double ratio = (double) w / (double) h;
				double error = Math.abs(Math.log(ratio / targetRatio));
				if (error < bestError - 1e-6 || (Math.abs(error - bestError) <= 1e-6 && (w * h) < (bestW * bestH))) {
					bestError = error;
					bestW = w;
					bestH = h;
				}
			}
		}
		return new int[]{bestW, bestH};
	}

	private static int[] inferPaintingSize(Path imageFile) {
		try {
			BufferedImage image = ImageIO.read(imageFile.toFile());
			if (image != null) {
				return inferPaintingSizeFromPixels(image.getWidth(), image.getHeight());
			}
		} catch (IOException e) {
			LOGGER.warn("Failed to read image dimensions from {}; defaulting to 1x1.", imageFile, e);
		}
		return new int[]{1, 1};
	}

	private static Path resolveFirstExistingImage(Path baseDir, String stem) {
		for (String ext : List.of(".png", ".jpg", ".jpeg")) {
			Path candidate = baseDir.resolve(stem + ext);
			if (Files.isRegularFile(candidate)) {
				return candidate.toAbsolutePath().normalize();
			}
		}
		return null;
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

	private static String sanitizeId(String raw) {
		if (raw == null) {
			return null;
		}
		String sanitized = raw.trim()
			.toLowerCase(Locale.ROOT)
			.replaceAll("[^a-z0-9_.-]+", "_")
			.replaceAll("_+", "_")
			.replaceAll("^_+|_+$", "");
		if (sanitized.isEmpty() || !VALID_ID.matcher(sanitized).matches()) {
			return null;
		}
		return sanitized;
	}

	private static String humanizeId(String id) {
		String[] parts = id.split("[_.-]+");
		StringBuilder sb = new StringBuilder();
		for (String part : parts) {
			if (part.isEmpty()) {
				continue;
			}
			if (!sb.isEmpty()) {
				sb.append(' ');
			}
			sb.append(Character.toUpperCase(part.charAt(0)));
			if (part.length() > 1) {
				sb.append(part.substring(1));
			}
		}
		return sb.isEmpty() ? id : sb.toString();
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
				.filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".json"))
				.sorted(Comparator.comparing(path -> path.getFileName().toString()))
				.toList();
		} catch (IOException e) {
			LOGGER.warn("Failed to list JSON files in {}.", dir, e);
			return Collections.emptyList();
		}
	}

	private static List<Path> listImageFiles(Path dir) {
		if (!Files.isDirectory(dir)) {
			return Collections.emptyList();
		}
		try (Stream<Path> stream = Files.list(dir)) {
			return stream
				.filter(Files::isRegularFile)
				.filter(path -> {
					String lower = path.getFileName().toString().toLowerCase(Locale.ROOT);
					return lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg");
				})
				.sorted(Comparator.comparing(path -> path.getFileName().toString()))
				.toList();
		} catch (IOException e) {
			LOGGER.warn("Failed to list image files in {}.", dir, e);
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
