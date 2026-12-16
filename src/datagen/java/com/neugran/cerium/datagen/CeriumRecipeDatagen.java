package com.neugran.cerium.datagen;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.Optional;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public final class CeriumRecipeDatagen {
	public static final String RECIPE_PREFIX = "data/minecraft/recipe/";
	public static final String SHAPED_TYPE = "minecraft:crafting_shaped";
	public static final int TRAPDOOR_OUTPUT_COUNT = 6;
	public static final int STAIRS_OUTPUT_COUNT = 8;

	private static final Gson GSON = new GsonBuilder()
		.setPrettyPrinting()
		.disableHtmlEscaping()
		.create();

	private CeriumRecipeDatagen() {
	}

	public static void main(String[] args) throws IOException {
		if (args.length < 2) {
			throw new IllegalArgumentException("Usage: CeriumRecipeDatagen <outputDir> <minecraftJar> [extraJars...]");
		}

		Path outputRoot = Path.of(args[0]);
		List<Path> jarPaths = new ArrayList<>();
		for (int i = 1; i < args.length; i++) {
			jarPaths.add(Path.of(args[i]));
		}

		GenerationResult result = generateFromJars(jarPaths, outputRoot);
		System.out.printf(
			"Cerium datagen complete: generated %d recipe overrides (%d trapdoors -> %d, %d stairs -> %d) in %s%n",
			result.totalCount(),
			result.trapdoorCount(),
			TRAPDOOR_OUTPUT_COUNT,
			result.stairsCount(),
			STAIRS_OUTPUT_COUNT,
			outputRoot.resolve(RECIPE_PREFIX)
		);
	}

	public static GenerationResult generateFromJars(List<Path> jarPaths, Path outputRoot) throws IOException {
		Path recipeOutDir = outputRoot.resolve(RECIPE_PREFIX);
		cleanDirectory(recipeOutDir);
		Files.createDirectories(recipeOutDir);

		int trapdoorCount = 0;
		int stairsCount = 0;

		for (Path jarPath : jarPaths) {
			if (!Files.isRegularFile(jarPath)) {
				continue;
			}
			try (ZipFile zip = new ZipFile(jarPath.toFile(), StandardCharsets.UTF_8)) {
				Enumeration<? extends ZipEntry> entries = zip.entries();
				while (entries.hasMoreElements()) {
					ZipEntry entry = entries.nextElement();
					String name = entry.getName();
					if (entry.isDirectory() || !name.startsWith(RECIPE_PREFIX) || !name.endsWith(".json")) {
						continue;
					}

					try (InputStream in = zip.getInputStream(entry);
						 InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
						JsonElement parsed = JsonParser.parseReader(reader);
						if (!parsed.isJsonObject()) {
							continue;
						}
						Optional<TransformedRecipe> transformed = transformRecipe(parsed.getAsJsonObject());
						if (transformed.isEmpty()) {
							continue;
						}

						TransformedRecipe recipe = transformed.get();
						String relativeName = name.substring(RECIPE_PREFIX.length());
						Path outFile = recipeOutDir.resolve(relativeName);
						Files.createDirectories(outFile.getParent());
						Files.writeString(outFile, GSON.toJson(recipe.json()) + "\n", StandardCharsets.UTF_8);

						if (recipe.kind() == RecipeKind.TRAPDOOR) {
							trapdoorCount++;
						} else if (recipe.kind() == RecipeKind.STAIRS) {
							stairsCount++;
						}
					}
				}
			}
		}

		if (trapdoorCount == 0 || stairsCount == 0) {
			throw new IllegalStateException(
				"Expected both trapdoor and stairs recipes in Minecraft JARs, but found trapdoors="
					+ trapdoorCount + ", stairs=" + stairsCount
			);
		}

		return new GenerationResult(trapdoorCount, stairsCount);
	}

	public static Optional<TransformedRecipe> transformRecipe(JsonObject original) {
		if (original == null) {
			return Optional.empty();
		}

		JsonElement typeElement = original.get("type");
		if (typeElement == null || !typeElement.isJsonPrimitive() || !SHAPED_TYPE.equals(typeElement.getAsString())) {
			return Optional.empty();
		}

		JsonElement resultElement = original.get("result");
		if (resultElement == null || !resultElement.isJsonObject()) {
			return Optional.empty();
		}

		JsonObject resultObj = resultElement.getAsJsonObject();
		JsonElement idElement = resultObj.get("id");
		if (idElement == null || !idElement.isJsonPrimitive()) {
			return Optional.empty();
		}

		String resultId = idElement.getAsString();
		RecipeKind kind;
		int newCount;
		if (resultId.endsWith("_trapdoor")) {
			kind = RecipeKind.TRAPDOOR;
			newCount = TRAPDOOR_OUTPUT_COUNT;
		} else if (resultId.endsWith("_stairs")) {
			kind = RecipeKind.STAIRS;
			newCount = STAIRS_OUTPUT_COUNT;
		} else {
			return Optional.empty();
		}

		JsonObject copy = original.deepCopy();
		copy.getAsJsonObject("result").addProperty("count", newCount);
		return Optional.of(new TransformedRecipe(kind, copy));
	}

	private static void cleanDirectory(Path dir) throws IOException {
		if (!Files.exists(dir)) {
			return;
		}
		try (var stream = Files.walk(dir)) {
			stream.sorted(Comparator.reverseOrder())
				.filter(path -> !path.equals(dir))
				.forEach(path -> {
					try {
						Files.deleteIfExists(path);
					} catch (IOException e) {
						throw new RuntimeException("Failed to delete " + path, e);
					}
				});
		}
	}

	public enum RecipeKind {
		TRAPDOOR,
		STAIRS
	}

	public record TransformedRecipe(RecipeKind kind, JsonObject json) {
	}

	public record GenerationResult(int trapdoorCount, int stairsCount) {
		public int totalCount() {
			return trapdoorCount + stairsCount;
		}
	}
}
