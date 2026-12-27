package com.hospital.block;

import com.hospital.HospitalMod;
import com.hospital.core.Resettable;
import com.hospital.window.VaultManager;
import com.hospital.window.WindowLockTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Owns mimic wall BlockState, per-player lock tracker, and client render cache.
 * Zero idle ticking — VaultManager only ticks windows with active lock timers.
 */
public class WindowBlockEntity extends BlockEntity implements Resettable {
	private static final String TAG_MIMIC = "MimicState";

	@Nullable
	private BlockState mimicState = null;
	private final WindowLockTracker lockTracker = new WindowLockTracker();

	// Client-side render cache to avoid per-frame model/sprite lookup
	public transient Object cachedSillSprite = null;
	public transient BlockState cachedForMimicState = null;
	public transient boolean mimicCacheInitialized = false;

	public WindowBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.WINDOW_BLOCK_ENTITY, pos, state);
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		if (!level.isClientSide() && HospitalMod.getMatchManager() != null) {
			HospitalMod.getMatchManager().getResetRegistry().register(this);
		}
	}

	@Override
	public void setRemoved() {
		super.setRemoved();
		if (this.level != null && !this.level.isClientSide() && HospitalMod.getMatchManager() != null) {
			HospitalMod.getMatchManager().getResetRegistry().unregister(getResetId());
			VaultManager.onWindowRemoved(this.worldPosition);
		}
	}

	@Override
	public String getResetId() {
		return "vault_window:" + this.worldPosition.toShortString();
	}

	@Override
	public void resetForNewMatch(MinecraftServer server) {
		this.lockTracker.reset();
	}

	@Nullable
	public BlockState getMimicState() {
		return this.mimicState;
	}

	public void setMimicState(@Nullable BlockState state) {
		this.mimicState = state;
		this.mimicCacheInitialized = false;
		setChanged();
		if (this.level != null) {
			BlockState selfState = getBlockState();
			this.level.sendBlockUpdated(this.worldPosition, selfState, selfState, Block.UPDATE_ALL);
		}
	}

	public WindowLockTracker getLockTracker() {
		return this.lockTracker;
	}

	@Override
	protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.saveAdditional(tag, registries);
		if (this.mimicState != null) {
			tag.put(TAG_MIMIC, NbtUtils.writeBlockState(this.mimicState));
		}
	}

	@Override
	protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
		super.loadAdditional(tag, registries);
		if (tag.contains(TAG_MIMIC)) {
			this.mimicState = NbtUtils.readBlockState(
					registries.lookupOrThrow(Registries.BLOCK),
					tag.getCompound(TAG_MIMIC)
			);
			if (this.mimicState.isAir()) {
				this.mimicState = null;
			}
		} else {
			this.mimicState = null;
		}
		this.mimicCacheInitialized = false;
	}

	@Override
	public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
		CompoundTag tag = new CompoundTag();
		saveAdditional(tag, registries);
		return tag;
	}

	@Nullable
	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}
}
