package com.neugran.cerium;

import com.neugran.cerium.config.CeriumConfig;
import com.neugran.cerium.portal.PortalEndpoint;
import com.neugran.cerium.portal.PortalLinkStore;
import com.neugran.cerium.portal.PortalPair;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PortalLinkStoreTest {
	@TempDir
	Path tempDir;

	@Test
	void linksBidirectionallyAcrossFullPortalRectangleAndPersistsToJson() {
		Path jsonPath = tempDir.resolve("cerium_portals.json");
		PortalLinkStore store = PortalLinkStore.load(jsonPath);

		PortalEndpoint overworld = new PortalEndpoint("minecraft:overworld", 800, 64, 10, "X", 2, 3);
		PortalEndpoint nether = new PortalEndpoint("minecraft:the_nether", 115, 70, 12, "Z", 2, 3);

		PortalPair created = store.link(overworld, nether);
		assertTrue(Files.exists(jsonPath));
		assertEquals(1, store.listPairs().size());

		// Reload from disk to verify JSON persistence
		PortalLinkStore reloaded = PortalLinkStore.load(jsonPath);
		assertEquals(1, reloaded.listPairs().size());

		// Match second column & top row of overworld X-axis portal (801, 66, 10)
		Optional<PortalPair> fromOverworld = reloaded.findPair("minecraft:overworld", 801, 66, 10);
		assertTrue(fromOverworld.isPresent());
		assertEquals(nether, fromOverworld.get().otherEnd("minecraft:overworld", 801, 66, 10));

		// Match second column & middle row of nether Z-axis portal (115, 71, 13)
		Optional<PortalPair> fromNether = reloaded.findPair("minecraft:the_nether", 115, 71, 13);
		assertTrue(fromNether.isPresent());
		assertEquals(overworld, fromNether.get().otherEnd("minecraft:the_nether", 115, 71, 13));

		// Nearby portal block outside rectangle is NOT linked
		assertFalse(reloaded.isLinked("minecraft:overworld", 802, 64, 10));
		assertFalse(reloaded.isLinked("minecraft:the_nether", 116, 70, 12));

		// Unlink by 8-char prefix
		String prefix = created.id().substring(0, 8);
		assertTrue(reloaded.unlinkById(prefix));
		assertTrue(reloaded.listPairs().isEmpty());
		assertTrue(PortalLinkStore.load(jsonPath).listPairs().isEmpty());
	}

	@Test
	void enforcesStrictOneToOneMappingWhenRelinkingOverlappingEndpoint() {
		Path jsonPath = tempDir.resolve("cerium_portals.json");
		PortalLinkStore store = PortalLinkStore.load(jsonPath);

		PortalEndpoint ow1 = new PortalEndpoint("minecraft:overworld", 0, 64, 0, "X", 2, 3);
		PortalEndpoint nether1 = new PortalEndpoint("minecraft:the_nether", 0, 64, 0, "X", 2, 3);
		PortalEndpoint ow2 = new PortalEndpoint("minecraft:overworld", 100, 64, 0, "X", 2, 3);

		store.link(ow1, nether1);
		assertTrue(store.isLinked("minecraft:overworld", 0, 64, 0));

		// Linking ow2 to nether1 replaces the previous pair containing nether1
		store.link(ow2, nether1);
		assertEquals(1, store.listPairs().size());
		assertFalse(store.isLinked("minecraft:overworld", 0, 64, 0));
		assertTrue(store.isLinked("minecraft:overworld", 100, 64, 0));
		assertEquals(ow2, store.findPair("minecraft:the_nether", 0, 64, 0).orElseThrow().otherEnd("minecraft:the_nether", 0, 64, 0));

		// Unlink by coordinates
		assertTrue(store.unlinkAt("minecraft:overworld", 101, 65, 0));
		assertTrue(store.listPairs().isEmpty());
	}

	@Test
	void appliesPortalLinkingPolicyByEntityCategory() {
		CeriumConfig.PortalLinkingConfig defaults = CeriumConfig.PortalLinkingConfig.defaults();
		assertTrue(defaults.shouldApply(true, false));   // player
		assertTrue(defaults.shouldApply(true, true));    // player riding vehicle
		assertTrue(defaults.shouldApply(false, true));   // empty minecart / boat
		assertFalse(defaults.shouldApply(false, false)); // mobs / items (preserves many-to-one farms)

		CeriumConfig.PortalLinkingConfig allEnabled = new CeriumConfig.PortalLinkingConfig(true, true, true, true, true);
		assertTrue(allEnabled.shouldApply(false, false));

		CeriumConfig.PortalLinkingConfig disabled = new CeriumConfig.PortalLinkingConfig(false, true, true, true, true);
		assertFalse(disabled.shouldApply(true, false));
		assertFalse(disabled.shouldApply(false, true));
	}
}
