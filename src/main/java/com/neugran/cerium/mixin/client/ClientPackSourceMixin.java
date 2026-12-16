package com.neugran.cerium.mixin.client;

import com.neugran.cerium.CeriumMod;
import com.neugran.cerium.content.InMemoryPackResources;
import net.minecraft.client.resources.ClientPackSource;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.BuiltInPackSource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

@Mixin(BuiltInPackSource.class)
public abstract class ClientPackSourceMixin {
	@Inject(method = "loadPacks", at = @At("TAIL"))
	private void cerium$registerBuiltInClientResources(Consumer<Pack> consumer, CallbackInfo ci) {
		if (!((Object) this instanceof ClientPackSource)) {
			return;
		}
		Map<String, byte[]> assets = CeriumMod.getContentManager().clientAssetEntries();
		if (assets.isEmpty()) {
			return;
		}

		PackLocationInfo location = new PackLocationInfo(
			CeriumMod.MOD_ID + "_resources",
			Component.literal("Cerium Resources"),
			PackSource.BUILT_IN,
			Optional.empty()
		);
		Pack.Metadata metadata = new Pack.Metadata(
			Component.literal("Cerium dynamic textures, sounds, and translations"),
			PackCompatibility.COMPATIBLE,
			FeatureFlagSet.of(),
			List.of()
		);
		PackSelectionConfig selectionConfig = new PackSelectionConfig(true, Pack.Position.TOP, false);
		Pack.ResourcesSupplier supplier = new Pack.ResourcesSupplier() {
			@Override
			public PackMetadataResources openMetadata(PackLocationInfo info) {
				return new InMemoryPackResources(info, assets);
			}

			@Override
			public Stream<PackResources> openResources(PackLocationInfo info, Pack.Metadata packMetadata) {
				return Stream.of(new InMemoryPackResources(info, assets));
			}
		};
		consumer.accept(new Pack(location, supplier, metadata, selectionConfig));
	}
}
