package com.neugran.cerium.content;

import java.util.List;
import java.util.Map;

public record RecipeSpec(
	String type,
	List<String> pattern,
	Map<String, String> key,
	List<String> ingredients,
	int count,
	String category,
	String group
) {
	public boolean isShaped() {
		return "shaped".equalsIgnoreCase(type) || "minecraft:crafting_shaped".equalsIgnoreCase(type);
	}

	public boolean isShapeless() {
		return "shapeless".equalsIgnoreCase(type) || "minecraft:crafting_shapeless".equalsIgnoreCase(type);
	}
}
