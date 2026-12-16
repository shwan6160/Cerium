package com.neugran.cerium.content;

import java.nio.file.Path;

public record DiscDefinition(
	String id,
	LocalizedText name,
	LocalizedText description,
	LocalizedLore lore,
	String baseItem,
	Path textureFile,
	Path soundFile,
	float lengthSeconds,
	int comparatorOutput,
	String rarity,
	RecipeSpec recipe
) {
}
