package com.hospital.core;

import net.minecraft.core.BlockPos;

public class PlayerMatchData {
	private PlayerRole role = PlayerRole.SPECTATOR;
	private SurvivorHealthState healthState = SurvivorHealthState.HEALTHY;
	private int chairStages = 0;
	private int stageTimerTicks = 0;
	private int invulnerabilityTicks = 0;
	private int speedModifierTicks = 0;
	private int postHitBoostTicks = 0;
	private int dischargeBlockTicks = 0;
	private int healProgressQuarterTicks = 0;
	private int bloodEmitCooldownTicks = 0;
	private int groanCooldownTicks = 80;
	private BlockPos seatedChairPos = null;
	private BlockPos pendingChairPos = null;
	private int eyelidTeleportTicks = 0;
	private int pendingExecutionTicks = 0;
	private boolean inVent = false;
	private String escapeRoute = "";

	public PlayerRole getRole() {
		return this.role;
	}

	public void setRole(PlayerRole role) {
		this.role = role == null ? PlayerRole.SPECTATOR : role;
	}

	public SurvivorHealthState getHealthState() {
		return this.healthState;
	}

	public void setHealthState(SurvivorHealthState healthState) {
		this.healthState = healthState == null ? SurvivorHealthState.HEALTHY : healthState;
	}

	public int getChairStages() {
		return this.chairStages;
	}

	public void setChairStages(int chairStages) {
		this.chairStages = Math.max(0, Math.min(3, chairStages));
	}

	public int getStageTimerTicks() {
		return this.stageTimerTicks;
	}

	public void setStageTimerTicks(int stageTimerTicks) {
		this.stageTimerTicks = Math.max(0, stageTimerTicks);
	}

	public int getInvulnerabilityTicks() {
		return this.invulnerabilityTicks;
	}

	public void setInvulnerabilityTicks(int invulnerabilityTicks) {
		this.invulnerabilityTicks = Math.max(0, invulnerabilityTicks);
	}

	public int getSpeedModifierTicks() {
		return this.speedModifierTicks;
	}

	public void setSpeedModifierTicks(int speedModifierTicks) {
		this.speedModifierTicks = Math.max(0, speedModifierTicks);
	}

	public int getPostHitBoostTicks() {
		return this.postHitBoostTicks;
	}

	public void setPostHitBoostTicks(int postHitBoostTicks) {
		this.postHitBoostTicks = Math.max(0, postHitBoostTicks);
	}

	public int getDischargeBlockTicks() {
		return this.dischargeBlockTicks;
	}

	public void setDischargeBlockTicks(int dischargeBlockTicks) {
		this.dischargeBlockTicks = Math.max(0, dischargeBlockTicks);
	}

	public int getDischargeSlowTicks() {
		return this.dischargeBlockTicks;
	}

	public void setDischargeSlowTicks(int dischargeSlowTicks) {
		this.dischargeBlockTicks = Math.max(0, dischargeSlowTicks);
	}

	public int getHealProgressTicks() {
		return this.healProgressQuarterTicks / 4;
	}

	public void setHealProgressTicks(int healProgressTicks) {
		this.healProgressQuarterTicks = Math.max(0, healProgressTicks) * 4;
	}

	public int getHealProgressQuarterTicks() {
		return this.healProgressQuarterTicks;
	}

	public void setHealProgressQuarterTicks(int healProgressQuarterTicks) {
		this.healProgressQuarterTicks = Math.max(0, healProgressQuarterTicks);
	}

	public int getBloodEmitCooldownTicks() {
		return this.bloodEmitCooldownTicks;
	}

	public void setBloodEmitCooldownTicks(int bloodEmitCooldownTicks) {
		this.bloodEmitCooldownTicks = Math.max(0, bloodEmitCooldownTicks);
	}

	public int getGroanCooldownTicks() {
		return this.groanCooldownTicks;
	}

	public void setGroanCooldownTicks(int groanCooldownTicks) {
		this.groanCooldownTicks = Math.max(0, groanCooldownTicks);
	}

	public BlockPos getSeatedChairPos() {
		return this.seatedChairPos;
	}

	public void setSeatedChairPos(BlockPos seatedChairPos) {
		this.seatedChairPos = seatedChairPos == null ? null : seatedChairPos.immutable();
	}

	public BlockPos getPendingChairPos() {
		return this.pendingChairPos;
	}

	public void setPendingChairPos(BlockPos pendingChairPos) {
		this.pendingChairPos = pendingChairPos == null ? null : pendingChairPos.immutable();
	}

	public int getEyelidTeleportTicks() {
		return this.eyelidTeleportTicks;
	}

	public void setEyelidTeleportTicks(int eyelidTeleportTicks) {
		this.eyelidTeleportTicks = Math.max(0, eyelidTeleportTicks);
	}

	public int getPendingExecutionTicks() {
		return this.pendingExecutionTicks;
	}

	public void setPendingExecutionTicks(int pendingExecutionTicks) {
		this.pendingExecutionTicks = Math.max(0, pendingExecutionTicks);
	}

	public boolean isInVent() {
		return this.inVent;
	}

	public void setInVent(boolean inVent) {
		this.inVent = inVent;
	}

	public String getEscapeRoute() {
		return this.escapeRoute;
	}

	public void setEscapeRoute(String escapeRoute) {
		this.escapeRoute = escapeRoute == null ? "" : escapeRoute;
	}

	public void tickTimers() {
		if (this.invulnerabilityTicks > 0) {
			this.invulnerabilityTicks--;
		}
		if (this.speedModifierTicks > 0) {
			this.speedModifierTicks--;
		}
		if (this.postHitBoostTicks > 0) {
			this.postHitBoostTicks--;
		}
		if (this.dischargeBlockTicks > 0) {
			this.dischargeBlockTicks--;
		}
	}

	public void resetForNewMatch() {
		this.healthState = SurvivorHealthState.HEALTHY;
		this.chairStages = 0;
		this.stageTimerTicks = 0;
		this.invulnerabilityTicks = 0;
		this.speedModifierTicks = 0;
		this.postHitBoostTicks = 0;
		this.dischargeBlockTicks = 0;
		this.healProgressQuarterTicks = 0;
		this.bloodEmitCooldownTicks = 0;
		this.groanCooldownTicks = 80;
		this.seatedChairPos = null;
		this.pendingChairPos = null;
		this.eyelidTeleportTicks = 0;
		this.pendingExecutionTicks = 0;
		this.inVent = false;
		this.escapeRoute = "";
	}
}
