package com.neugran.cerium.content;

import java.nio.file.Path;
import java.util.List;

public record FoodDefinition(
	String id,
	LocalizedText name,
	LocalizedLore lore,
	String baseItem,
	Path textureFile,
	int nutrition,
	float saturation,
	float consumeSeconds,
	boolean canAlwaysEat,
	String animation,
	String remainder,
	List<StatusEffectSpec> effects,
	RecipeSpec recipe
) {
	public record StatusEffectSpec(
		String id,
		int duration,
		int amplifier,
		float probability
	) {
	}
}
