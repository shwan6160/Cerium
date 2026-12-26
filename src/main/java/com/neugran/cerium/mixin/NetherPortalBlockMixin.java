package com.neugran.cerium.mixin;

import com.neugran.cerium.CeriumMod;
import com.neugran.cerium.config.CeriumConfig;
import com.neugran.cerium.portal.PortalEndpoint;
import com.neugran.cerium.portal.PortalLinkStore;
import com.neugran.cerium.portal.PortalPair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.BlockUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiTypeIds;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Comparator;
import java.util.Optional;

@Mixin(NetherPortalBlock.class)
public abstract class NetherPortalBlockMixin {
	@Shadow
	private static TeleportTransition getDimensionTransitionFromExit(
		Entity entity,
		BlockPos entryPos,
		BlockUtil.FoundRectangle exitPortal,
		ServerLevel newLevel,
		TeleportTransition.PostTeleportTransition postTeleportTransition
	) {
		throw new AssertionError();
	}

	@Inject(method = "getExitPortal", at = @At("HEAD"), cancellable = true)
	private void cerium$resolvePairedExitPortal(
		ServerLevel newLevel,
		Entity entity,
		BlockPos entryPos,
		BlockPos scaledExitPos,
		boolean isToNether,
		WorldBorder worldBorder,
		CallbackInfoReturnable<TeleportTransition> cir
	) {
		CeriumConfig.PortalLinkingConfig portalConfig = CeriumMod.getConfig().portalLinking();
		if (!cerium$shouldApplyToEntity(entity, portalConfig)) {
			return;
		}
		if (!(entity.level() instanceof ServerLevel sourceLevel)) {
			return;
		}

		PortalEndpoint entryEndpoint = cerium$detectPortalEndpoint(sourceLevel, entryPos);
		if (entryEndpoint == null) {
			return;
		}

		String sourceDim = sourceLevel.dimension().identifier().toString();
		String targetDim = newLevel.dimension().identifier().toString();
		PortalLinkStore store = CeriumMod.getPortalStore(newLevel.getServer());

		// 1. Check for an existing 1:1 link for this entry portal.
		Optional<PortalPair> existingPair = store.findPair(sourceDim, entryPos.getX(), entryPos.getY(), entryPos.getZ());
		if (existingPair.isPresent()) {
			PortalPair pair = existingPair.get();
			PortalEndpoint linkedTarget = pair.otherEnd(sourceDim, entryPos.getX(), entryPos.getY(), entryPos.getZ());
			if (linkedTarget != null && linkedTarget.dimension().equals(targetDim)) {
				BlockPos activeExitPos = cerium$findActivePortalBlock(newLevel, linkedTarget);
				if (activeExitPos != null) {
					BlockUtil.FoundRectangle exitRect = cerium$getPortalRectangle(newLevel, activeExitPos);
					TeleportTransition.PostTeleportTransition post =
						TeleportTransition.PLAY_PORTAL_SOUND.then(e -> e.placePortalTicket(activeExitPos));
					cir.setReturnValue(getDimensionTransitionFromExit(entity, entryPos, exitRect, newLevel, post));
					return;
				}
				// Partner portal was destroyed; remove stale link and re-pair below.
				store.removePair(pair);
				CeriumMod.LOGGER.info(
					"Removed stale Cerium portal link {} because target {} no longer exists.",
					pair.id(),
					linkedTarget.formatShort()
				);
			}
		}

		// 2. Unpaired entry portal: follow vanilla search for an unpaired portal in radius if enabled.
		if (portalConfig.reuseUnpairedExistingPortal()) {
			Optional<BlockPos> unpairedPos = cerium$findClosestUnpairedPortal(
				newLevel,
				scaledExitPos,
				isToNether,
				worldBorder,
				targetDim,
				store
			);
			if (unpairedPos.isPresent()) {
				BlockPos exitPos = unpairedPos.get();
				BlockUtil.FoundRectangle exitRect = cerium$getPortalRectangle(newLevel, exitPos);
				PortalEndpoint exitEndpoint = cerium$endpointFromRectangle(targetDim, newLevel, exitRect);
				PortalPair linked = store.link(entryEndpoint, exitEndpoint);
				CeriumMod.LOGGER.info(
					"Cerium linked portal [{}] {} <-> {} (entity={}, class={})",
					linked.id().substring(0, 8),
					entryEndpoint.formatShort(),
					exitEndpoint.formatShort(),
					entity.getType().toShortString(),
					entity.getClass().getSimpleName()
				);
				TeleportTransition.PostTeleportTransition post =
					TeleportTransition.PLAY_PORTAL_SOUND.then(e -> e.placePortalTicket(exitPos));
				cir.setReturnValue(getDimensionTransitionFromExit(entity, entryPos, exitRect, newLevel, post));
				return;
			}
		}

		// 3. No unpaired portal available: create a brand-new portal and link 1:1.
		if (entity.isSpectator()) {
			cir.setReturnValue(null);
			return;
		}

		Direction.Axis entryAxis = sourceLevel.getBlockState(entryPos)
			.getOptionalValue(NetherPortalBlock.AXIS)
			.orElse(Direction.Axis.X);
		Optional<BlockUtil.FoundRectangle> created = newLevel.getPortalForcer().createPortal(scaledExitPos, entryAxis);
		if (created.isEmpty()) {
			CeriumMod.LOGGER.error("Unable to create a portal, likely target out of worldborder");
			cir.setReturnValue(null);
			return;
		}

		BlockUtil.FoundRectangle createdRect = created.get();
		PortalEndpoint exitEndpoint = cerium$endpointFromRectangle(targetDim, newLevel, createdRect);
		PortalPair linked = store.link(entryEndpoint, exitEndpoint);
		CeriumMod.LOGGER.info(
			"Cerium linked portal [{}] {} <-> {} (entity={}, class={})",
			linked.id().substring(0, 8),
			entryEndpoint.formatShort(),
			exitEndpoint.formatShort(),
			entity.getType().toShortString(),
			entity.getClass().getSimpleName()
		);
		TeleportTransition.PostTeleportTransition post =
			TeleportTransition.PLAY_PORTAL_SOUND.then(TeleportTransition.PLACE_PORTAL_TICKET);
		cir.setReturnValue(getDimensionTransitionFromExit(entity, entryPos, createdRect, newLevel, post));
	}

	@Unique
	private static boolean cerium$shouldApplyToEntity(Entity entity, CeriumConfig.PortalLinkingConfig config) {
		boolean isPlayer = entity instanceof ServerPlayer
			|| entity.getPassengers().stream().anyMatch(passenger -> passenger instanceof ServerPlayer);
		boolean isVehicle = entity instanceof VehicleEntity;
		return config.shouldApply(isPlayer, isVehicle);
	}

	@Unique
	private static Optional<BlockPos> cerium$findClosestUnpairedPortal(
		ServerLevel targetLevel,
		BlockPos origin,
		boolean isToNether,
		WorldBorder worldBorder,
		String targetDim,
		PortalLinkStore store
	) {
		PoiManager poiManager = targetLevel.getPoiManager();
		int searchRadius = isToNether ? 16 : 128;
		poiManager.ensureLoadedAndValid(targetLevel, origin, searchRadius);
		return poiManager.getInSquare(
				holder -> holder.is(PoiTypeIds.NETHER_PORTAL),
				origin,
				searchRadius,
				PoiManager.Occupancy.ANY
			)
			.map(PoiRecord::getPos)
			.filter(worldBorder::isWithinBounds)
			.filter(pos -> targetLevel.getBlockState(pos).hasProperty(BlockStateProperties.HORIZONTAL_AXIS))
			.filter(pos -> !store.isLinked(targetDim, pos.getX(), pos.getY(), pos.getZ()))
			.min(Comparator.<BlockPos>comparingDouble(pos -> pos.distSqr(origin)).thenComparingInt(BlockPos::getY));
	}

	@Unique
	private static BlockPos cerium$findActivePortalBlock(ServerLevel level, PortalEndpoint endpoint) {
		BlockPos corner = new BlockPos(endpoint.x(), endpoint.y(), endpoint.z());
		if (level.getBlockState(corner).hasProperty(BlockStateProperties.HORIZONTAL_AXIS)) {
			return corner;
		}
		boolean zAxis = "Z".equals(endpoint.axis());
		for (int dy = 0; dy < endpoint.height(); dy++) {
			for (int dw = 0; dw < endpoint.width(); dw++) {
				BlockPos candidate = zAxis
					? new BlockPos(endpoint.x(), endpoint.y() + dy, endpoint.z() + dw)
					: new BlockPos(endpoint.x() + dw, endpoint.y() + dy, endpoint.z());
				if (level.getBlockState(candidate).hasProperty(BlockStateProperties.HORIZONTAL_AXIS)) {
					return candidate;
				}
			}
		}
		return null;
	}

	@Unique
	private static BlockUtil.FoundRectangle cerium$getPortalRectangle(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		Direction.Axis axis = state.getValue(BlockStateProperties.HORIZONTAL_AXIS);
		return BlockUtil.getLargestRectangleAround(
			pos,
			axis,
			21,
			Direction.Axis.Y,
			21,
			candidate -> level.getBlockState(candidate) == state
		);
	}

	@Unique
	private static PortalEndpoint cerium$detectPortalEndpoint(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		if (!state.hasProperty(BlockStateProperties.HORIZONTAL_AXIS)) {
			return null;
		}
		BlockUtil.FoundRectangle rect = cerium$getPortalRectangle(level, pos);
		String dim = level.dimension().identifier().toString();
		return cerium$endpointFromRectangle(dim, level, rect);
	}

	@Unique
	private static PortalEndpoint cerium$endpointFromRectangle(
		String dimension,
		ServerLevel level,
		BlockUtil.FoundRectangle rect
	) {
		Direction.Axis axis = level.getBlockState(rect.minCorner)
			.getOptionalValue(BlockStateProperties.HORIZONTAL_AXIS)
			.orElse(Direction.Axis.X);
		return new PortalEndpoint(
			dimension,
			rect.minCorner.getX(),
			rect.minCorner.getY(),
			rect.minCorner.getZ(),
			axis == Direction.Axis.Z ? "Z" : "X",
			rect.axis1Size,
			rect.axis2Size
		);
	}
}
