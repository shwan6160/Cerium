package com.neugran.cerium.portal;

public record PortalPair(
	String id,
	PortalEndpoint a,
	PortalEndpoint b
) {
	public boolean isValid() {
		return id != null && !id.isBlank() && a != null && b != null && a.isValid() && b.isValid();
	}

	public boolean contains(String dimension, int x, int y, int z) {
		return a.contains(dimension, x, y, z) || b.contains(dimension, x, y, z);
	}

	public PortalEndpoint otherEnd(String dimension, int x, int y, int z) {
		if (a.contains(dimension, x, y, z)) {
			return b;
		}
		if (b.contains(dimension, x, y, z)) {
			return a;
		}
		return null;
	}
}
