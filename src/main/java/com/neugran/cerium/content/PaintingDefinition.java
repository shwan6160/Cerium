package com.neugran.cerium.content;

import java.nio.file.Path;

public record PaintingDefinition(
	String id,
	LocalizedText title,
	LocalizedText author,
	Path imageFile,
	int width,
	int height,
	boolean placeable,
	RecipeSpec recipe
) {
	public static final int MIN_SIZE = 1;
	public static final int MAX_SIZE = 16;
}
