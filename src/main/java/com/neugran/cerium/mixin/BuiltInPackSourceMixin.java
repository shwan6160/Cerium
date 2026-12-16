package com.neugran.cerium.mixin;

import com.neugran.cerium.CeriumMod;
import com.neugran.cerium.content.InMemoryPackResources;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.world.flag.FeatureFlagSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

@Mixin(BuiltInPackSource.class)
public abstract class BuiltInPackSourceMixin {
	@Inject(method = "loadPacks", at = @At("TAIL"))
	private void cerium$registerBuiltInDataPacks(Consumer<Pack> consumer, CallbackInfo ci) {
		if (!((Object) this instanceof ServerPacksSource)) {
			return;
		}
		FabricLoader loader = FabricLoader.getInstance();

		// 1. Mount Cerium JAR data/ (e.g., trapdoor/stairs recipe overrides) when Fabric API's resource loader is absent.
		if (!loader.isModLoaded("fabric-resource-loader-v0") && !loader.isModLoaded("fabric-resource-loader-v1")) {
			Optional<ModContainer> modContainer = loader.getModContainer(CeriumMod.MOD_ID);
			if (modContainer.isPresent()) {
				List<Path> dataRoots = modContainer.get().getRootPaths().stream()
					.filter(root -> Files.isDirectory(root.resolve("data")))
					.toList();
				if (!dataRoots.isEmpty()) {
					PackLocationInfo location = new PackLocationInfo(
						CeriumMod.MOD_ID,
						Component.literal("Cerium"),
						PackSource.BUILT_IN,
						Optional.empty()
					);
					Pack.Metadata metadata = new Pack.Metadata(
						Component.literal("Cerium built-in recipe overrides"),
						PackCompatibility.COMPATIBLE,
						FeatureFlagSet.of(),
						List.of()
					);
					PackSelectionConfig selectionConfig = new PackSelectionConfig(true, Pack.Position.TOP, false);
					Pack.ResourcesSupplier supplier = new Pack.ResourcesSupplier() {
						@Override
						public PackMetadataResources openMetadata(PackLocationInfo info) {
							return new PathPackResources(info, dataRoots.getFirst());
						}

						@Override
						public Stream<PackResources> openResources(PackLocationInfo info, Pack.Metadata packMetadata) {
							return dataRoots.stream().map(root -> new PathPackResources(info, root));
						}
					};
					consumer.accept(new Pack(location, supplier, metadata, selectionConfig));
				}
			}
		}

		// 2. Always mount dynamic in-memory data from <gameDir>/cerium/ (foods, discs, jukebox_song, recipes).
		Map<String, byte[]> dynamicEntries = CeriumMod.getContentManager().serverDataEntries();
		if (!dynamicEntries.isEmpty()) {
			PackLocationInfo location = new PackLocationInfo(
				CeriumMod.MOD_ID + "_content",
				Component.literal("Cerium Content"),
				PackSource.BUILT_IN,
				Optional.empty()
			);
			Pack.Metadata metadata = new Pack.Metadata(
				Component.literal("Cerium dynamic custom content"),
				PackCompatibility.COMPATIBLE,
				FeatureFlagSet.of(),
				List.of()
			);
			PackSelectionConfig selectionConfig = new PackSelectionConfig(true, Pack.Position.TOP, false);
			Pack.ResourcesSupplier supplier = new Pack.ResourcesSupplier() {
				@Override
				public PackMetadataResources openMetadata(PackLocationInfo info) {
					return new InMemoryPackResources(info, dynamicEntries);
				}

				@Override
				public Stream<PackResources> openResources(PackLocationInfo info, Pack.Metadata packMetadata) {
					return Stream.of(new InMemoryPackResources(info, dynamicEntries));
				}
			};
			consumer.accept(new Pack(location, supplier, metadata, selectionConfig));
		}
	}
}
