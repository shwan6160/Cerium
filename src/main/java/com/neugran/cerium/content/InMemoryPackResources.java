package com.neugran.cerium.content;

import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.AbstractPackMetadataResources;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.IoSupplier;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public final class InMemoryPackResources extends AbstractPackMetadataResources implements PackResources {
	private final Map<String, byte[]> entries;

	public InMemoryPackResources(PackLocationInfo location, Map<String, byte[]> entries) {
		super(location);
		this.entries = entries;
	}

	@Override
	public IoSupplier<InputStream> getRootResource(String... elements) {
		String path = String.join("/", elements);
		byte[] data = entries.get(path);
		return data == null ? null : () -> new ByteArrayInputStream(data);
	}

	@Override
	public IoSupplier<InputStream> getResource(PackType type, Identifier location) {
		String path = type.getDirectory() + "/" + location.getNamespace() + "/" + location.getPath();
		byte[] data = entries.get(path);
		return data == null ? null : () -> new ByteArrayInputStream(data);
	}

	@Override
	public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
		String rootPrefix = type.getDirectory() + "/" + namespace + "/";
		String searchPrefix = path.isEmpty() ? rootPrefix : rootPrefix + path + "/";
		for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
			String fullPath = entry.getKey();
			if (fullPath.startsWith(searchPrefix)) {
				String relativePath = fullPath.substring(rootPrefix.length());
				Identifier id = Identifier.tryBuild(namespace, relativePath);
				if (id != null) {
					byte[] data = entry.getValue();
					output.accept(id, () -> new ByteArrayInputStream(data));
				}
			}
		}
	}

	@Override
	public Set<String> getNamespaces(PackType type) {
		String dirPrefix = type.getDirectory() + "/";
		Set<String> namespaces = new LinkedHashSet<>();
		for (String key : entries.keySet()) {
			if (!key.startsWith(dirPrefix)) {
				continue;
			}
			int slash = key.indexOf('/', dirPrefix.length());
			if (slash > dirPrefix.length()) {
				namespaces.add(key.substring(dirPrefix.length(), slash));
			}
		}
		return Collections.unmodifiableSet(namespaces);
	}

	@Override
	public void close() {
		// No external handles to close.
	}
}
