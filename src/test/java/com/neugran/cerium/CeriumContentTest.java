package com.neugran.cerium;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.neugran.cerium.content.CeriumContentLoader;
import com.neugran.cerium.content.CeriumContentRegistry;
import com.neugran.cerium.content.CeriumHttpPackServer;
import com.neugran.cerium.content.CeriumPackGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CeriumContentTest {
	@TempDir
	Path tempDir;

	@Test
	void loadsFoodsDiscsAndGeneratesDataAndResourcePacksWithI18n() throws IOException {
		Path foodsDir = tempDir.resolve("foods");
		Path discsDir = tempDir.resolve("discs");
		Path langDir = tempDir.resolve("lang");
		Files.createDirectories(foodsDir);
		Files.createDirectories(discsDir);
		Files.createDirectories(langDir);

		Files.write(foodsDir.resolve("apple_pie.png"), new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47});
		Files.writeString(foodsDir.resolve("apple_pie.json"), """
			{
			  "id": "apple_pie",
			  "name": {
			    "en_us": "Apple Pie",
			    "ko_kr": "사과 파이"
			  },
			  "lore": {
			    "en_us": ["Sweet homemade pie"],
			    "ko_kr": ["달콤한 수제 파이"]
			  },
			  "baseItem": "minecraft:pumpkin_pie",
			  "texture": "apple_pie.png",
			  "nutrition": 8,
			  "saturation": 6.4,
			  "consumeSeconds": 1.6,
			  "remainder": "minecraft:bowl",
			  "effects": [
			    { "id": "minecraft:regeneration", "duration": 100, "amplifier": 0, "probability": 1.0 }
			  ],
			  "recipe": {
			    "type": "shapeless",
			    "ingredients": ["minecraft:apple", "minecraft:sugar", "minecraft:wheat"],
			    "count": 2
			  }
			}
			""", StandardCharsets.UTF_8);

		Files.write(discsDir.resolve("midnight.png"), new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47});
		Files.write(discsDir.resolve("midnight.ogg"), new byte[]{0x4F, 0x67, 0x67, 0x53});
		Files.writeString(discsDir.resolve("midnight.json"), """
			{
			  "id": "midnight",
			  "name": {
			    "en_us": "Music Disc",
			    "ko_kr": "음반"
			  },
			  "description": {
			    "en_us": "Neugran - Midnight",
			    "ko_kr": "Neugran - 미드나잇"
			  },
			  "texture": "midnight.png",
			  "sound": "midnight.ogg",
			  "lengthSeconds": 185.0,
			  "comparatorOutput": 15,
			  "rarity": "rare",
			  "recipe": {
			    "type": "shaped",
			    "pattern": [" # ", "#D#", " # "],
			    "key": { "#": "minecraft:amethyst_shard", "D": "minecraft:music_disc_13" }
			  }
			}
			""", StandardCharsets.UTF_8);

		Files.writeString(langDir.resolve("ko_kr.json"), """
			{
			  "cerium.extra.greeting": "안녕하세요"
			}
			""", StandardCharsets.UTF_8);

		CeriumContentRegistry registry = CeriumContentLoader.load(tempDir);
		assertEquals(1, registry.foods().size());
		assertEquals(1, registry.discs().size());
		assertTrue(registry.hasResourcePackAssets());

		Map<String, byte[]> serverData = CeriumPackGenerator.buildServerDataEntries(registry);
		assertTrue(serverData.containsKey("data/cerium/recipe/apple_pie.json"));
		assertTrue(serverData.containsKey("data/cerium/jukebox_song/midnight.json"));
		assertTrue(serverData.containsKey("data/cerium/recipe/midnight.json"));

		JsonObject pieRecipe = JsonParser.parseString(
			new String(serverData.get("data/cerium/recipe/apple_pie.json"), StandardCharsets.UTF_8)
		).getAsJsonObject();
		assertEquals("minecraft:crafting_shapeless", pieRecipe.get("type").getAsString());
		JsonObject pieResult = pieRecipe.getAsJsonObject("result");
		assertEquals(2, pieResult.get("count").getAsInt());
		JsonObject pieComponents = pieResult.getAsJsonObject("components");
		assertEquals("item.cerium.apple_pie", pieComponents.getAsJsonObject("minecraft:item_name").get("translate").getAsString());
		assertEquals("Apple Pie", pieComponents.getAsJsonObject("minecraft:item_name").get("fallback").getAsString());
		assertEquals("cerium:apple_pie", pieComponents.get("minecraft:item_model").getAsString());
		assertEquals("minecraft:bowl", pieComponents.getAsJsonObject("minecraft:use_remainder").get("id").getAsString());

		JsonObject discRecipe = JsonParser.parseString(
			new String(serverData.get("data/cerium/recipe/midnight.json"), StandardCharsets.UTF_8)
		).getAsJsonObject();
		assertEquals("cerium:midnight", discRecipe.getAsJsonObject("result").getAsJsonObject("components").get("minecraft:jukebox_playable").getAsString());

		JsonObject song = JsonParser.parseString(
			new String(serverData.get("data/cerium/jukebox_song/midnight.json"), StandardCharsets.UTF_8)
		).getAsJsonObject();
		assertEquals(15, song.get("comparator_output").getAsInt());
		assertEquals("cerium:music_disc.midnight", song.getAsJsonObject("sound_event").get("sound_id").getAsString());
		assertEquals("jukebox_song.cerium.midnight", song.getAsJsonObject("description").get("translate").getAsString());

		Map<String, byte[]> clientAssets = CeriumPackGenerator.buildClientAssetEntries(registry);
		Path zipPath = tempDir.resolve("generated/cerium-resourcepack.zip");
		CeriumPackGenerator.BuiltResourcePack built = CeriumPackGenerator.buildResourcePackZip(clientAssets, zipPath);
		assertNotNull(built);
		assertTrue(Files.exists(zipPath));
		assertEquals(40, built.sha1Hex().length());

		try (ZipFile zip = new ZipFile(zipPath.toFile())) {
			assertNotNull(zip.getEntry("pack.mcmeta"));
			assertNotNull(zip.getEntry("assets/cerium/items/apple_pie.json"));
			assertNotNull(zip.getEntry("assets/cerium/models/item/apple_pie.json"));
			assertNotNull(zip.getEntry("assets/cerium/textures/item/apple_pie.png"));
			assertNotNull(zip.getEntry("assets/cerium/sounds.json"));
			assertNotNull(zip.getEntry("assets/cerium/sounds/records/midnight.ogg"));
			assertNotNull(zip.getEntry("assets/cerium/lang/en_us.json"));
			assertNotNull(zip.getEntry("assets/cerium/lang/ko_kr.json"));

			String koJson = new String(zip.getInputStream(zip.getEntry("assets/cerium/lang/ko_kr.json")).readAllBytes(), StandardCharsets.UTF_8);
			JsonObject ko = JsonParser.parseString(koJson).getAsJsonObject();
			assertEquals("사과 파이", ko.get("item.cerium.apple_pie").getAsString());
			assertEquals("달콤한 수제 파이", ko.get("item.cerium.apple_pie.lore.0").getAsString());
			assertEquals("Neugran - 미드나잇", ko.get("jukebox_song.cerium.midnight").getAsString());
			assertEquals("안녕하세요", ko.get("cerium.extra.greeting").getAsString());
		}
	}

	@Test
	void embeddedHttpServerServesGeneratedZip() throws Exception {
		byte[] dummyZip = "PK-test-zip".getBytes(StandardCharsets.UTF_8);
		CeriumPackGenerator.BuiltResourcePack pack = new CeriumPackGenerator.BuiltResourcePack(
			CeriumPackGenerator.RESOURCE_PACK_UUID,
			null,
			dummyZip,
			"0123456789abcdef0123456789abcdef01234567"
		);

		CeriumHttpPackServer httpServer = new CeriumHttpPackServer();
		try {
			httpServer.startOrUpdate("127.0.0.1", 0, pack);
			int port = httpServer.getBoundPort();
			assertTrue(port > 0);

			HttpClient client = HttpClient.newHttpClient();
			HttpRequest request = HttpRequest.newBuilder()
				.uri(URI.create("http://127.0.0.1:" + port + CeriumHttpPackServer.PACK_PATH))
				.GET()
				.build();
			HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());

			assertEquals(200, response.statusCode());
			assertEquals("\"0123456789abcdef0123456789abcdef01234567\"", response.headers().firstValue("ETag").orElse(""));
			assertArrayEquals(dummyZip, response.body());
		} finally {
			httpServer.stop();
		}
	}
}
