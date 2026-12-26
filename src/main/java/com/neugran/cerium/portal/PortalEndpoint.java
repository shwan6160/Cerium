package com.neugran.cerium.portal;

import java.util.Locale;

public record PortalEndpoint(
	String dimension,
	int x,
	int y,
	int z,
	String axis,
	int width,
	int height
) {
	public PortalEndpoint {
		dimension = dimension == null ? "" : dimension.trim();
		axis = "Z".equalsIgnoreCase(axis) ? "Z" : "X";
		width = Math.max(1, width);
		height = Math.max(1, height);
	}

	public boolean isValid() {
		return !dimension.isEmpty();
	}

	public boolean contains(String dim, int px, int py, int pz) {
		if (!dimension.equals(dim)) {
			return false;
		}
		if (py < y || py >= y + height) {
			return false;
		}
		if ("Z".equals(axis)) {
			return px == x && pz >= z && pz < z + width;
		}
		return pz == z && px >= x && px < x + width;
	}

	public boolean overlaps(PortalEndpoint other) {
		if (other == null || !dimension.equals(other.dimension)) {
			return false;
		}
		int maxY = y + height - 1;
		int otherMaxY = other.y + other.height - 1;
		if (maxY < other.y || otherMaxY < y) {
			return false;
		}
		int maxX = "X".equals(axis) ? x + width - 1 : x;
		int maxZ = "Z".equals(axis) ? z + width - 1 : z;
		int otherMaxX = "X".equals(other.axis) ? other.x + other.width - 1 : other.x;
		int otherMaxZ = "Z".equals(other.axis) ? other.z + other.width - 1 : other.z;
		return x <= otherMaxX && other.x <= maxX && z <= otherMaxZ && other.z <= maxZ;
	}

	public String formatShort() {
		return String.format(
			Locale.ROOT,
			"%s (%d, %d, %d) [%s %dx%d]",
			dimension,
			x,
			y,
			z,
			axis,
			width,
			height
		);
	}
}
