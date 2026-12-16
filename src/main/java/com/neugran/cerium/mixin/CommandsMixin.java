package com.neugran.cerium.mixin;

import com.mojang.brigadier.CommandDispatcher;
import com.neugran.cerium.command.CeriumCommands;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Commands.class)
public abstract class CommandsMixin {
	@Inject(method = "registerVanillaCommands", at = @At("TAIL"))
	private static void cerium$registerCommands(
		CommandDispatcher<CommandSourceStack> dispatcher,
		Commands.CommandSelection selection,
		CommandBuildContext context,
		CallbackInfo ci
	) {
		CeriumCommands.register(dispatcher);
	}
}
