package com.neugran.cerium.mixin;

import com.mojang.datafixers.util.Either;
import com.neugran.cerium.CeriumMod;
import com.neugran.cerium.config.CeriumConfig;
import com.neugran.cerium.logic.EnchantmentCapResolver;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryLoadTask;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceManagerRegistryLoadTask;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

@Mixin(RegistryLoadTask.class)
public abstract class RegistryLoadTaskMixin<T> {
	@Shadow
	protected abstract ResourceKey<? extends Registry<T>> registryKey();

	@Unique
	private AtomicInteger cerium$modifiedCount;

	@ModifyVariable(method = "registerElements", at = @At("HEAD"), argsOnly = true)
	private Stream<RegistryLoadTask.PendingRegistration<T>> cerium$expandEnchantmentMaxLevels(
		Stream<RegistryLoadTask.PendingRegistration<T>> elements
	) {
		if (!((Object) this instanceof ResourceManagerRegistryLoadTask<?>)) {
			return elements;
		}
		if (!Registries.ENCHANTMENT.equals(this.registryKey())) {
			return elements;
		}

		CeriumConfig config = CeriumMod.reloadConfig();
		AtomicInteger modifiedCount = new AtomicInteger();
		this.cerium$modifiedCount = modifiedCount;

		return elements.map(pending -> cerium$transformEntry(pending, config, modifiedCount));
	}

	@Inject(method = "registerElements", at = @At("TAIL"))
	private void cerium$logEnchantmentExpansion(
		Stream<RegistryLoadTask.PendingRegistration<T>> elements,
		CallbackInfo ci
	) {
		AtomicInteger modifiedCount = this.cerium$modifiedCount;
		if (modifiedCount != null) {
			this.cerium$modifiedCount = null;
			CeriumMod.LOGGER.info(
				"Cerium updated max_level for {} enchantment entries.",
				modifiedCount.get()
			);
		}
	}

	@Unique
	@SuppressWarnings("unchecked")
	private static <T> RegistryLoadTask.PendingRegistration<T> cerium$transformEntry(
		RegistryLoadTask.PendingRegistration<T> pending,
		CeriumConfig config,
		AtomicInteger modifiedCount
	) {
		Optional<T> maybeValue = pending.value().left();
		if (maybeValue.isEmpty() || !(maybeValue.get() instanceof Enchantment original)) {
			return pending;
		}

		Enchantment.EnchantmentDefinition oldDef = original.definition();
		String enchantmentId = pending.key().identifier().toString();
		int newMaxLevel = EnchantmentCapResolver.resolveMaxLevel(enchantmentId, oldDef.maxLevel(), config);

		if (newMaxLevel == oldDef.maxLevel()) {
			return pending;
		}

		Enchantment.EnchantmentDefinition updatedDef = new Enchantment.EnchantmentDefinition(
			oldDef.supportedItems(),
			oldDef.primaryItems(),
			oldDef.weight(),
			newMaxLevel,
			oldDef.minCost(),
			oldDef.maxCost(),
			oldDef.anvilCost(),
			oldDef.slots()
		);

		Enchantment updatedEnchantment = new Enchantment(
			original.description(),
			updatedDef,
			original.exclusiveSet(),
			original.effects()
		);

		// Clear knownPackInfo so RegistrySynchronization sends the updated Enchantment definition to vanilla clients.
		RegistrationInfo updatedInfo = new RegistrationInfo(
			Optional.empty(),
			pending.registrationInfo().lifecycle()
		);

		modifiedCount.incrementAndGet();
		return new RegistryLoadTask.PendingRegistration<>(
			pending.key(),
			Either.left((T) updatedEnchantment),
			updatedInfo
		);
	}
}
