package com.neugran.cerium;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.neugran.cerium.datagen.CeriumRecipeDatagen;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CeriumRecipeDatagenTest {
	@Test
	void transformsShapedTrapdoorToCountSix() {
		JsonObject wooden = JsonParser.parseString("""
			{
			  "type": "minecraft:crafting_shaped",
			  "pattern": ["###", "###"],
			  "key": { "#": "minecraft:oak_planks" },
			  "result": { "id": "minecraft:oak_trapdoor", "count": 2 }
			}
			""").getAsJsonObject();

		JsonObject iron = JsonParser.parseString("""
			{
			  "type": "minecraft:crafting_shaped",
			  "pattern": ["##", "##"],
			  "key": { "#": "minecraft:iron_ingot" },
			  "result": { "id": "minecraft:iron_trapdoor" }
			}
			""").getAsJsonObject();

		Optional<CeriumRecipeDatagen.TransformedRecipe> woodenOut = CeriumRecipeDatagen.transformRecipe(wooden);
		Optional<CeriumRecipeDatagen.TransformedRecipe> ironOut = CeriumRecipeDatagen.transformRecipe(iron);

		assertTrue(woodenOut.isPresent());
		assertEquals(CeriumRecipeDatagen.RecipeKind.TRAPDOOR, woodenOut.get().kind());
		assertEquals(6, woodenOut.get().json().getAsJsonObject("result").get("count").getAsInt());

		assertTrue(ironOut.isPresent());
		assertEquals(CeriumRecipeDatagen.RecipeKind.TRAPDOOR, ironOut.get().kind());
		assertEquals(6, ironOut.get().json().getAsJsonObject("result").get("count").getAsInt());
	}

	@Test
	void transformsShapedStairsToCountEight() {
		JsonObject stairs = JsonParser.parseString("""
			{
			  "type": "minecraft:crafting_shaped",
			  "pattern": ["#  ", "## ", "###"],
			  "key": { "#": "minecraft:oak_planks" },
			  "result": { "id": "minecraft:oak_stairs", "count": 4 }
			}
			""").getAsJsonObject();

		Optional<CeriumRecipeDatagen.TransformedRecipe> out = CeriumRecipeDatagen.transformRecipe(stairs);

		assertTrue(out.isPresent());
		assertEquals(CeriumRecipeDatagen.RecipeKind.STAIRS, out.get().kind());
		assertEquals(8, out.get().json().getAsJsonObject("result").get("count").getAsInt());
	}

	@Test
	void ignoresStonecuttingShapelessAndOtherRecipes() {
		JsonObject stonecutting = JsonParser.parseString("""
			{
			  "type": "minecraft:stonecutting",
			  "ingredient": "minecraft:stone",
			  "result": { "id": "minecraft:stone_stairs", "count": 1 }
			}
			""").getAsJsonObject();

		JsonObject waxing = JsonParser.parseString("""
			{
			  "type": "minecraft:crafting_shapeless",
			  "ingredients": ["minecraft:copper_trapdoor", "minecraft:honeycomb"],
			  "result": { "id": "minecraft:waxed_copper_trapdoor", "count": 1 }
			}
			""").getAsJsonObject();

		JsonObject door = JsonParser.parseString("""
			{
			  "type": "minecraft:crafting_shaped",
			  "pattern": ["##", "##", "##"],
			  "key": { "#": "minecraft:oak_planks" },
			  "result": { "id": "minecraft:oak_door", "count": 3 }
			}
			""").getAsJsonObject();

		assertTrue(CeriumRecipeDatagen.transformRecipe(stonecutting).isEmpty());
		assertTrue(CeriumRecipeDatagen.transformRecipe(waxing).isEmpty());
		assertTrue(CeriumRecipeDatagen.transformRecipe(door).isEmpty());
	}

	@Test
	void generatedRecipeOverridesAreValidAndComplete() throws IOException {
		Path recipeDir = Path.of("src/main/generated/data/minecraft/recipe");
		assertTrue(Files.isDirectory(recipeDir), "Generated recipe directory should exist");

		int trapdoors = 0;
		int stairs = 0;
		try (Stream<Path> files = Files.list(recipeDir)) {
			for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
				JsonObject obj = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
				assertEquals("minecraft:crafting_shaped", obj.get("type").getAsString(), "Unexpected type in " + file);
				JsonObject result = obj.getAsJsonObject("result");
				String id = result.get("id").getAsString();
				int count = result.get("count").getAsInt();
				if (id.endsWith("_trapdoor")) {
					assertEquals(6, count, "Expected count 6 for " + file);
					trapdoors++;
				} else if (id.endsWith("_stairs")) {
					assertEquals(8, count, "Expected count 8 for " + file);
					stairs++;
				} else {
					throw new AssertionError("Unexpected recipe override target: " + id);
				}
			}
		}

		assertEquals(15, trapdoors);
		assertEquals(102, stairs);
	}
}
