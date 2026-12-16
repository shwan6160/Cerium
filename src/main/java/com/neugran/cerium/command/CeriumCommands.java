package com.neugran.cerium.command;

import com.google.gson.JsonObject;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.neugran.cerium.CeriumMod;
import com.neugran.cerium.content.CeriumContentRegistry;
import com.neugran.cerium.content.CeriumPackGenerator;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;

import java.util.concurrent.CompletableFuture;

public final class CeriumCommands {
	private CeriumCommands() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(
			Commands.literal("cerium")
				.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.then(
					Commands.literal("give")
						.then(
							Commands.argument("id", StringArgument.word())
								.suggests(((ServerOnlyCustomSuggestion) CeriumCommands::suggestIds).toBrigadier())
								.executes(ctx -> executeGive(ctx, StringArgument.getString(ctx, "id"), 1))
								.then(
									Commands.argument("count", IntegerArgument.integer(1, 64))
										.executes(ctx -> executeGive(
											ctx,
											StringArgument.getString(ctx, "id"),
											IntegerArgument.getInteger(ctx, "count")
										))
								)
						)
				)
				.then(
					Commands.literal("list")
						.executes(CeriumCommands::executeList)
				)
		);
	}

	private static CompletableFuture<Suggestions> suggestIds(
		MinecraftServer server,
		CommandContext<? extends net.minecraft.commands.suggestions.SuggestionContext> ctx,
		SuggestionsBuilder builder
	) {
		String remaining = builder.getRemainingLowerCase();
		for (String id : CeriumMod.getContentManager().registry().allItemIds()) {
			if (id.startsWith(remaining)) {
				builder.suggest(id);
			}
		}
		return builder.buildFuture();
	}

	private static int executeList(CommandContext<CommandSourceStack> ctx) {
		CeriumContentRegistry registry = CeriumMod.getContentManager().registry();
		var ids = registry.allItemIds();
		if (ids.isEmpty()) {
			ctx.getSource().sendSuccess(() -> Component.literal("No Cerium custom items loaded."), false);
		} else {
			ctx.getSource().sendSuccess(
				() -> Component.literal("Cerium custom items (" + ids.size() + "): " + String.join(", ", ids)),
				false
			);
		}
		return ids.size();
	}

	private static int executeGive(CommandContext<CommandSourceStack> ctx, String id, int count) throws CommandSyntaxException {
		CommandSourceStack source = ctx.getSource();
		ServerPlayer player = source.getPlayerOrException();

		CeriumContentRegistry registry = CeriumMod.getContentManager().registry();
		JsonObject itemJson = CeriumPackGenerator.buildItemStackJson(registry, id, count);
		if (itemJson == null) {
			source.sendFailure(Component.literal("Unknown Cerium item: " + id));
			return 0;
		}

		RegistryOps<com.google.gson.JsonElement> ops = source.getServer().registryAccess().createSerializationContext(JsonOps.INSTANCE);
		DataResult<ItemStack> parsed = ItemStack.CODEC.parse(ops, itemJson);
		if (parsed.error().isPresent()) {
			source.sendFailure(Component.literal("Failed to create Cerium item '" + id + "': " + parsed.error().get().message()));
			return 0;
		}

		ItemStack stack = parsed.result().orElse(ItemStack.EMPTY);
		if (stack.isEmpty()) {
			source.sendFailure(Component.literal("Failed to create Cerium item: " + id));
			return 0;
		}

		if (!player.getInventory().add(stack)) {
			player.drop(stack, false, Prediction.SERVER_ONLY);
		}

		source.sendSuccess(
			() -> Component.literal("Gave " + count + "x cerium:" + id + " to " + player.getName().getString()),
			true
		);
		return 1;
	}
}
