package com.neugran.cerium.mixin;

import com.neugran.cerium.CeriumMod;
import com.neugran.cerium.logic.AnvilCostPolicy;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.DataSlot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin {
	@Shadow
	@Final
	private DataSlot cost;

	@Inject(
		method = "createResult",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/world/inventory/DataSlot;get()I",
			ordinal = 1
		)
	)
	private void cerium$applyAnvilCostCap(CallbackInfo ci) {
		int currentCost = this.cost.get();
		int cappedCost = AnvilCostPolicy.applyCostCap(currentCost, CeriumMod.getConfig());
		if (cappedCost != currentCost) {
			this.cost.set(cappedCost);
		}
	}

	@ModifyConstant(
		method = "createResult",
		constant = @Constant(intValue = 40, ordinal = 2)
	)
	private int cerium$modifyTooExpensiveLimit(int original) {
		return AnvilCostPolicy.resolveTooExpensiveLimit(CeriumMod.getConfig());
	}
}
