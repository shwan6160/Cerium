package com.neugran.cerium.mixin;

import com.neugran.cerium.CeriumMod;
import com.neugran.cerium.config.CeriumConfig;
import com.neugran.cerium.content.CeriumPackGenerator;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

@Mixin(PlayerList.class)
public abstract class PlayerListMixin {
	@Shadow
	@Final
	private MinecraftServer server;

	@Inject(method = "placeNewPlayer", at = @At("TAIL"))
	private void cerium$pushResourcePack(
		Connection connection,
		ServerPlayer player,
		CommonListenerCookie cookie,
		CallbackInfo ci
	) {
		if (this.server.isSingleplayer()) {
			return;
		}
		CeriumConfig.ResourcePackConfig rpConfig = CeriumMod.getConfig().resourcePack();
		if (!rpConfig.enabled() || rpConfig.publicUrl().isEmpty()) {
			return;
		}
		CeriumPackGenerator.BuiltResourcePack builtPack = CeriumMod.getContentManager().builtResourcePack();
		if (builtPack == null) {
			return;
		}

		Optional<Component> prompt = rpConfig.prompt().isEmpty()
			? Optional.empty()
			: Optional.of(Component.literal(rpConfig.prompt()));

		player.connection.send(new ClientboundResourcePackPushPacket(
			builtPack.uuid(),
			rpConfig.publicUrl(),
			builtPack.sha1Hex(),
			rpConfig.required(),
			prompt
		));
	}
}
