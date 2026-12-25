package com.neugran.cerium.content;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class CeriumPackGenerator {
	public static final String NAMESPACE = "cerium";
	public static final int RESOURCE_PACK_FORMAT = 104;
	public static final UUID RESOURCE_PACK_UUID = UUID.nameUUIDFromBytes("cerium:resourcepack".getBytes(StandardCharsets.UTF_8));

	private static final Gson GSON = new GsonBuilder()
		.setPrettyPrinting()
		.disableHtmlEscaping()
		.create();

	private CeriumPackGenerator() {
	}

	public static JsonObject buildFoodItemStackJson(FoodDefinition food, int count) {
		JsonObject stack = new JsonObject();
		stack.addProperty("id", food.baseItem());
		stack.addProperty("count", Math.clamp(count, 1, 64));

		JsonObject components = new JsonObject();

		JsonObject customData = new JsonObject();
		customData.addProperty("cerium:item", NAMESPACE + ":" + food.id());
		components.add("minecraft:custom_data", customData);

		components.add("minecraft:item_name", food.name().toMinecraftComponent("item." + NAMESPACE + "." + food.id()));

		if (!food.lore().isEmpty()) {
			components.add("minecraft:lore", food.lore().toMinecraftLoreArray("item." + NAMESPACE + "." + food.id() + ".lore"));
		}

		if (food.textureFile() != null) {
			components.addProperty("minecraft:item_model", NAMESPACE + ":" + food.id());
		}

		JsonObject foodComponent = new JsonObject();
		foodComponent.addProperty("nutrition", food.nutrition());
		foodComponent.addProperty("saturation", food.saturation());
		foodComponent.addProperty("can_always_eat", food.canAlwaysEat());
		components.add("minecraft:food", foodComponent);

		JsonObject consumable = new JsonObject();
		consumable.addProperty("consume_seconds", food.consumeSeconds());
		consumable.addProperty("animation", food.animation());
		if (!food.effects().isEmpty()) {
			JsonArray onConsumeEffects = new JsonArray();
			for (FoodDefinition.StatusEffectSpec effect : food.effects()) {
				JsonObject apply = new JsonObject();
				apply.addProperty("type", "minecraft:apply_effects");
				JsonArray effectList = new JsonArray();
				JsonObject mobEffect = new JsonObject();
				mobEffect.addProperty("id", effect.id());
				mobEffect.addProperty("duration", effect.duration());
				mobEffect.addProperty("amplifier", effect.amplifier());
				effectList.add(mobEffect);
				apply.add("effects", effectList);
				apply.addProperty("probability", effect.probability());
				onConsumeEffects.add(apply);
			}
			consumable.add("on_consume_effects", onConsumeEffects);
		}
		components.add("minecraft:consumable", consumable);

		if (food.remainder() != null && !food.remainder().isBlank()) {
			JsonObject remainder = new JsonObject();
			remainder.addProperty("id", food.remainder());
			components.add("minecraft:use_remainder", remainder);
		}

		stack.add("components", components);
		return stack;
	}

	public static JsonObject buildDiscItemStackJson(DiscDefinition disc, int count) {
		JsonObject stack = new JsonObject();
		stack.addProperty("id", disc.baseItem());
		stack.addProperty("count", Math.clamp(count, 1, 64));

		JsonObject components = new JsonObject();

		JsonObject customData = new JsonObject();
		customData.addProperty("cerium:item", NAMESPACE + ":" + disc.id());
		components.add("minecraft:custom_data", customData);

		components.add("minecraft:item_name", disc.name().toMinecraftComponent("item." + NAMESPACE + "." + disc.id()));

		if (!disc.lore().isEmpty()) {
			components.add("minecraft:lore", disc.lore().toMinecraftLoreArray("item." + NAMESPACE + "." + disc.id() + ".lore"));
		}

		if (disc.textureFile() != null) {
			components.addProperty("minecraft:item_model", NAMESPACE + ":" + disc.id());
		}

		components.addProperty("minecraft:rarity", disc.rarity());
		components.addProperty("minecraft:max_stack_size", 1);
		components.addProperty("minecraft:jukebox_playable", NAMESPACE + ":" + disc.id());

		stack.add("components", components);
		return stack;
	}

	public static JsonObject buildPaintingItemStackJson(PaintingDefinition painting, int count) {
		JsonObject stack = new JsonObject();
		stack.addProperty("id", "minecraft:painting");
		stack.addProperty("count", Math.clamp(count, 1, 64));

		JsonObject components = new JsonObject();
		components.addProperty("minecraft:painting/variant", NAMESPACE + ":" + painting.id());
		stack.add("components", components);
		return stack;
	}

	public static JsonObject buildItemStackJson(CeriumContentRegistry registry, String id, int count) {
		FoodDefinition food = registry.foods().get(id);
		if (food != null) {
			return buildFoodItemStackJson(food, count);
		}
		DiscDefinition disc = registry.discs().get(id);
		if (disc != null) {
			return buildDiscItemStackJson(disc, count);
		}
		PaintingDefinition painting = registry.paintings().get(id);
		if (painting != null) {
			return buildPaintingItemStackJson(painting, count);
		}
		return null;
	}

	public static Map<String, byte[]> buildServerDataEntries(CeriumContentRegistry registry) {
		Map<String, byte[]> entries = new TreeMap<>();

		for (FoodDefinition food : registry.foods().values()) {
			if (food.recipe() != null) {
				JsonObject result = buildFoodItemStackJson(food, food.recipe().count());
				JsonObject recipe = buildRecipeJson(food.recipe(), result);
				entries.put("data/" + NAMESPACE + "/recipe/" + food.id() + ".json", toJsonBytes(recipe));
			}
		}

		for (DiscDefinition disc : registry.discs().values()) {
			JsonObject song = buildJukeboxSongJson(disc);
			entries.put("data/" + NAMESPACE + "/jukebox_song/" + disc.id() + ".json", toJsonBytes(song));

			if (disc.recipe() != null) {
				JsonObject result = buildDiscItemStackJson(disc, disc.recipe().count());
				JsonObject recipe = buildRecipeJson(disc.recipe(), result);
				entries.put("data/" + NAMESPACE + "/recipe/" + disc.id() + ".json", toJsonBytes(recipe));
			}
		}

		List<String> placeablePaintings = new ArrayList<>();
		for (PaintingDefinition painting : registry.paintings().values()) {
			JsonObject variant = buildPaintingVariantJson(painting);
			entries.put("data/" + NAMESPACE + "/painting_variant/" + painting.id() + ".json", toJsonBytes(variant));

			if (painting.placeable()) {
				placeablePaintings.add(NAMESPACE + ":" + painting.id());
			}

			if (painting.recipe() != null) {
				JsonObject result = buildPaintingItemStackJson(painting, painting.recipe().count());
				JsonObject recipe = buildRecipeJson(painting.recipe(), result);
				entries.put("data/" + NAMESPACE + "/recipe/" + painting.id() + ".json", toJsonBytes(recipe));
			}
		}

		if (!placeablePaintings.isEmpty()) {
			JsonObject tag = new JsonObject();
			tag.addProperty("replace", false);
			JsonArray values = new JsonArray();
			for (String paintingId : placeablePaintings) {
				values.add(paintingId);
			}
			tag.add("values", values);
			entries.put("data/minecraft/tags/painting_variant/placeable.json", toJsonBytes(tag));
		}

		return Collections.unmodifiableMap(entries);
	}

	public static Map<String, byte[]> buildClientAssetEntries(CeriumContentRegistry registry) throws IOException {
		if (!registry.hasResourcePackAssets()) {
			return Collections.emptyMap();
		}

		Map<String, byte[]> entries = new TreeMap<>();
		Map<String, Map<String, String>> localeTable = new LinkedHashMap<>();
		JsonObject soundsJson = new JsonObject();

		for (FoodDefinition food : registry.foods().values()) {
			food.name().collectTranslations("item." + NAMESPACE + "." + food.id(), localeTable);
			food.lore().collectTranslations("item." + NAMESPACE + "." + food.id() + ".lore", localeTable);

			if (food.textureFile() != null) {
				addItemTextureEntries(entries, food.id(), food.textureFile(), "minecraft:item/generated");
			}
		}

		for (DiscDefinition disc : registry.discs().values()) {
			disc.name().collectTranslations("item." + NAMESPACE + "." + disc.id(), localeTable);
			disc.description().collectTranslations("jukebox_song." + NAMESPACE + "." + disc.id(), localeTable);
			disc.lore().collectTranslations("item." + NAMESPACE + "." + disc.id() + ".lore", localeTable);

			if (disc.textureFile() != null) {
				addItemTextureEntries(entries, disc.id(), disc.textureFile(), "minecraft:item/template_music_disc");
			}

			if (disc.soundFile() != null) {
				entries.put("assets/" + NAMESPACE + "/sounds/records/" + disc.id() + ".ogg", Files.readAllBytes(disc.soundFile()));
				JsonObject soundEntry = new JsonObject();
				JsonArray soundsArray = new JsonArray();
				JsonObject soundSpec = new JsonObject();
				soundSpec.addProperty("name", NAMESPACE + ":records/" + disc.id());
				soundSpec.addProperty("stream", true);
				soundsArray.add(soundSpec);
				soundEntry.add("sounds", soundsArray);
				soundsJson.add("music_disc." + disc.id(), soundEntry);
			}
		}

		for (PaintingDefinition painting : registry.paintings().values()) {
			if (painting.title() != null) {
				painting.title().collectTranslations("painting." + NAMESPACE + "." + painting.id() + ".title", localeTable);
			}
			if (painting.author() != null) {
				painting.author().collectTranslations("painting." + NAMESPACE + "." + painting.id() + ".author", localeTable);
			}
			if (painting.imageFile() != null) {
				entries.put(
					"assets/" + NAMESPACE + "/textures/painting/" + painting.id() + ".png",
					readAsPngBytes(painting.imageFile())
				);
			}
		}

		for (Map.Entry<String, Map<String, String>> extra : registry.extraLangFiles().entrySet()) {
			localeTable.computeIfAbsent(extra.getKey(), ignored -> new LinkedHashMap<>())
				.putAll(extra.getValue());
		}

		if (!soundsJson.isEmpty()) {
			entries.put("assets/" + NAMESPACE + "/sounds.json", toJsonBytes(soundsJson));
		}

		for (Map.Entry<String, Map<String, String>> locale : localeTable.entrySet()) {
			if (locale.getValue().isEmpty()) {
				continue;
			}
			JsonObject langObj = new JsonObject();
			for (Map.Entry<String, String> kv : locale.getValue().entrySet()) {
				langObj.addProperty(kv.getKey(), kv.getValue());
			}
			entries.put("assets/" + NAMESPACE + "/lang/" + locale.getKey() + ".json", toJsonBytes(langObj));
		}

		if (entries.isEmpty()) {
			return Collections.emptyMap();
		}

		entries.put("pack.mcmeta", toJsonBytes(buildPackMcmeta()));
		return Collections.unmodifiableMap(entries);
	}

	public static BuiltResourcePack buildResourcePackZip(Map<String, byte[]> entries, Path outputZipPath) throws IOException {
		if (entries.isEmpty()) {
			return null;
		}

		ByteArrayOutputStream baos = new ByteArrayOutputStream();
		try (ZipOutputStream zos = new ZipOutputStream(baos)) {
			for (Map.Entry<String, byte[]> entry : new TreeMap<>(entries).entrySet()) {
				ZipEntry zipEntry = new ZipEntry(entry.getKey());
				zipEntry.setTime(0L);
				zos.putNextEntry(zipEntry);
				zos.write(entry.getValue());
				zos.closeEntry();
			}
		}

		byte[] zipBytes = baos.toByteArray();
		String sha1 = computeSha1Hex(zipBytes);

		if (outputZipPath != null) {
			Path parent = outputZipPath.getParent();
			if (parent != null) {
				Files.createDirectories(parent);
			}
			Files.write(outputZipPath, zipBytes);
			Files.writeString(
				outputZipPath.resolveSibling(outputZipPath.getFileName() + ".sha1"),
				sha1 + "\n",
				StandardCharsets.UTF_8
			);
		}

		return new BuiltResourcePack(RESOURCE_PACK_UUID, outputZipPath, zipBytes, sha1);
	}

	private static byte[] readAsPngBytes(Path imageFile) throws IOException {
		byte[] raw = Files.readAllBytes(imageFile);
		if (hasPngSignature(raw)) {
			return raw;
		}
		BufferedImage image = ImageIO.read(imageFile.toFile());
		if (image == null) {
			throw new IOException("Unsupported or unreadable image file: " + imageFile);
		}
		ByteArrayOutputStream baos = new ByteArrayOutputStream();
		if (!ImageIO.write(image, "png", baos)) {
			throw new IOException("PNG encoder unavailable for image file: " + imageFile);
		}
		return baos.toByteArray();
	}

	private static boolean hasPngSignature(byte[] data) {
		return data.length >= 8
			&& data[0] == (byte) 0x89
			&& data[1] == 0x50
			&& data[2] == 0x4E
			&& data[3] == 0x47
			&& data[4] == 0x0D
			&& data[5] == 0x0A
			&& data[6] == 0x1A
			&& data[7] == 0x0A;
	}

	private static void addItemTextureEntries(
		Map<String, byte[]> entries,
		String id,
		Path textureFile,
		String parentModel
	) throws IOException {
		JsonObject clientItem = new JsonObject();
		JsonObject modelRef = new JsonObject();
		modelRef.addProperty("type", "minecraft:model");
		modelRef.addProperty("model", NAMESPACE + ":item/" + id);
		clientItem.add("model", modelRef);
		entries.put("assets/" + NAMESPACE + "/items/" + id + ".json", toJsonBytes(clientItem));

		JsonObject itemModel = new JsonObject();
		itemModel.addProperty("parent", parentModel);
		JsonObject textures = new JsonObject();
		textures.addProperty("layer0", NAMESPACE + ":item/" + id);
		itemModel.add("textures", textures);
		entries.put("assets/" + NAMESPACE + "/models/item/" + id + ".json", toJsonBytes(itemModel));

		entries.put("assets/" + NAMESPACE + "/textures/item/" + id + ".png", readAsPngBytes(textureFile));
	}

	private static JsonObject buildPaintingVariantJson(PaintingDefinition painting) {
		JsonObject variant = new JsonObject();
		variant.addProperty("asset_id", NAMESPACE + ":" + painting.id());
		variant.addProperty("width", painting.width());
		variant.addProperty("height", painting.height());
		if (painting.title() != null) {
			JsonObject titleComp = painting.title().toMinecraftComponent("painting." + NAMESPACE + "." + painting.id() + ".title");
			titleComp.addProperty("color", "yellow");
			variant.add("title", titleComp);
		}
		if (painting.author() != null) {
			JsonObject authorComp = painting.author().toMinecraftComponent("painting." + NAMESPACE + "." + painting.id() + ".author");
			authorComp.addProperty("color", "gray");
			variant.add("author", authorComp);
		}
		return variant;
	}

	private static JsonObject buildJukeboxSongJson(DiscDefinition disc) {
		JsonObject song = new JsonObject();
		song.addProperty("comparator_output", disc.comparatorOutput());
		song.add("description", disc.description().toMinecraftComponent("jukebox_song." + NAMESPACE + "." + disc.id()));
		song.addProperty("length_in_seconds", disc.lengthSeconds());

		JsonObject soundEvent = new JsonObject();
		soundEvent.addProperty("sound_id", NAMESPACE + ":music_disc." + disc.id());
		song.add("sound_event", soundEvent);
		return song;
	}

	private static JsonObject buildRecipeJson(RecipeSpec spec, JsonObject result) {
		JsonObject recipe = new JsonObject();
		if (spec.isShaped()) {
			recipe.addProperty("type", "minecraft:crafting_shaped");
			if (spec.category() != null && !spec.category().isBlank()) {
				recipe.addProperty("category", spec.category());
			}
			if (spec.group() != null && !spec.group().isBlank()) {
				recipe.addProperty("group", spec.group());
			}
			JsonObject keyObj = new JsonObject();
			for (Map.Entry<String, String> entry : spec.key().entrySet()) {
				keyObj.addProperty(entry.getKey(), entry.getValue());
			}
			recipe.add("key", keyObj);
			JsonArray patternArr = new JsonArray();
			for (String row : spec.pattern()) {
				patternArr.add(row);
			}
			recipe.add("pattern", patternArr);
		} else {
			recipe.addProperty("type", "minecraft:crafting_shapeless");
			if (spec.category() != null && !spec.category().isBlank()) {
				recipe.addProperty("category", spec.category());
			}
			if (spec.group() != null && !spec.group().isBlank()) {
				recipe.addProperty("group", spec.group());
			}
			JsonArray ingredientsArr = new JsonArray();
			for (String ing : spec.ingredients()) {
				ingredientsArr.add(ing);
			}
			recipe.add("ingredients", ingredientsArr);
		}
		recipe.add("result", result);
		return recipe;
	}

	private static JsonObject buildPackMcmeta() {
		JsonObject root = new JsonObject();
		JsonObject pack = new JsonObject();
		pack.addProperty("description", "Cerium Custom Content Resources");
		pack.addProperty("min_format", RESOURCE_PACK_FORMAT);
		pack.addProperty("max_format", RESOURCE_PACK_FORMAT);
		root.add("pack", pack);
		return root;
	}

	private static byte[] toJsonBytes(JsonObject obj) {
		return (GSON.toJson(obj) + "\n").getBytes(StandardCharsets.UTF_8);
	}

	private static String computeSha1Hex(byte[] data) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-1");
			return HexFormat.of().formatHex(digest.digest(data));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("SHA-1 algorithm not available", e);
		}
	}

	public record BuiltResourcePack(
		UUID uuid,
		Path zipPath,
		byte[] bytes,
		String sha1Hex
	) {
	}
}
