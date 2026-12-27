package com.hospital.escape.helicopter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Pure-Java deterministic finite state machine for the Roof Helicopter escape.
 * Handles parts installation gating, 4-seat boarding, Pilot promotion on exit,
 * 2.5s takeoff countdown (boardable!), Doctor 2.0s eject vs countdown race,
 * and Doctor Wailing Scream 10.0s takeoff block (no effect once FLYING starts).
 */
public final class HelicopterStateMachine {
	public enum Phase {
		INCOMPLETE,
		READY,
		BOARDING,
		COUNTDOWN,
		FLYING,
		DEPARTED
	}

	public static final int MAX_PASSENGERS = 4;

	private Phase phase = Phase.INCOMPLETE;
	private boolean bladeInstalled = false;
	private boolean windshieldInstalled = false;
	private int fuelInstalled = 0;
	private int fuelRequired = 5;

	private int countdownTicks = 0;
	private int countdownTotalTicks = 50; // 2.5s
	private int screamBlockTicks = 0;
	private int flyTicks = 0;
	private int flyTotalTicks = 60; // 3.0s placeholder fly-up

	private final List<UUID> passengers = new ArrayList<>(MAX_PASSENGERS);

	// Doctor eject tracking
	private UUID ejectingDoctorId = null;
	private int ejectProgressTicks = 0;
	private int ejectTotalTicks = 40; // 2.0s

	public HelicopterStateMachine(int fuelRequired) {
		this.fuelRequired = Math.max(1, fuelRequired);
	}

	public void reset(int fuelRequired) {
		this.phase = Phase.INCOMPLETE;
		this.bladeInstalled = false;
		this.windshieldInstalled = false;
		this.fuelInstalled = 0;
		this.fuelRequired = Math.max(1, fuelRequired);
		this.countdownTicks = 0;
		this.screamBlockTicks = 0;
		this.flyTicks = 0;
		this.passengers.clear();
		this.ejectingDoctorId = null;
		this.ejectProgressTicks = 0;
	}

	public Phase getPhase() {
		return this.phase;
	}

	public boolean isBladeInstalled() {
		return this.bladeInstalled;
	}

	public boolean isWindshieldInstalled() {
		return this.windshieldInstalled;
	}

	public int getFuelInstalled() {
		return this.fuelInstalled;
	}

	public int getFuelRequired() {
		return this.fuelRequired;
	}

	public int getCountdownTicks() {
		return this.countdownTicks;
	}

	public int getCountdownTotalTicks() {
		return this.countdownTotalTicks;
	}

	public int getScreamBlockTicks() {
		return this.screamBlockTicks;
	}

	public int getFlyTicks() {
		return this.flyTicks;
	}

	public boolean isEjectShaking() {
		return this.ejectingDoctorId != null && this.ejectProgressTicks > 0;
	}

	public int getEjectProgressTicks() {
		return this.ejectProgressTicks;
	}

	public int getEjectTotalTicks() {
		return this.ejectTotalTicks;
	}

	public UUID getEjectingDoctorId() {
		return this.ejectingDoctorId;
	}

	public List<UUID> getPassengers() {
		return Collections.unmodifiableList(this.passengers);
	}

	public boolean isPassenger(UUID id) {
		return id != null && this.passengers.contains(id);
	}

	public boolean isPilot(UUID id) {
		return id != null && !this.passengers.isEmpty() && this.passengers.get(0).equals(id);
	}

	public boolean isComplete() {
		return this.bladeInstalled && this.windshieldInstalled && this.fuelInstalled >= this.fuelRequired;
	}

	/**
	 * Installs blade, windshield, or 1 fuel canister. Returns true if phase just transitioned to READY.
	 */
	public boolean installBlade() {
		if (this.phase != Phase.INCOMPLETE || this.bladeInstalled) {
			return false;
		}
		this.bladeInstalled = true;
		return checkBecomeReady();
	}

	public boolean installWindshield() {
		if (this.phase != Phase.INCOMPLETE || this.windshieldInstalled) {
			return false;
		}
		this.windshieldInstalled = true;
		return checkBecomeReady();
	}

	public boolean installFuel() {
		if (this.phase != Phase.INCOMPLETE || this.fuelInstalled >= this.fuelRequired) {
			return false;
		}
		this.fuelInstalled++;
		return checkBecomeReady();
	}

	private boolean checkBecomeReady() {
		if (this.phase == Phase.INCOMPLETE && isComplete()) {
			this.phase = Phase.READY;
			return true;
		}
		return false;
	}

	public void forceComplete() {
		this.bladeInstalled = true;
		this.windshieldInstalled = true;
		this.fuelInstalled = this.fuelRequired;
		if (this.phase == Phase.INCOMPLETE) {
			this.phase = Phase.READY;
		}
	}

	public boolean tryBoard(UUID survivorId) {
		if (survivorId == null) {
			return false;
		}
		if (this.phase != Phase.READY && this.phase != Phase.BOARDING && this.phase != Phase.COUNTDOWN) {
			return false;
		}
		if (this.passengers.contains(survivorId) || this.passengers.size() >= MAX_PASSENGERS) {
			return false;
		}
		this.passengers.add(survivorId);
		if (this.phase == Phase.READY) {
			this.phase = Phase.BOARDING;
		}
		return true;
	}

	public boolean tryExit(UUID survivorId) {
		if (survivorId == null) {
			return false;
		}
		if (this.phase != Phase.BOARDING && this.phase != Phase.COUNTDOWN) {
			return false;
		}
		if (!this.passengers.remove(survivorId)) {
			return false;
		}
		if (this.passengers.isEmpty()) {
			this.phase = Phase.READY;
			this.countdownTicks = 0;
			cancelEject();
		}
		return true;
	}

	public boolean tryStartEngine(UUID actorId, int takeoffDelayTicks) {
		if (!isPilot(actorId)) {
			return false;
		}
		if (this.phase != Phase.BOARDING) {
			return false;
		}
		if (this.screamBlockTicks > 0) {
			return false;
		}
		this.countdownTotalTicks = Math.max(1, takeoffDelayTicks);
		this.countdownTicks = this.countdownTotalTicks;
		this.phase = Phase.COUNTDOWN;
		// Once the 2.5s takeoff countdown begins, Doctor can no longer eject!
		cancelEject();
		return true;
	}

	public boolean tryStartEject(UUID doctorId, int holdTicks) {
		if (doctorId == null || this.phase != Phase.BOARDING || this.passengers.isEmpty()) {
			return false;
		}
		if (this.ejectingDoctorId != null && !this.ejectingDoctorId.equals(doctorId)) {
			return false;
		}
		this.ejectingDoctorId = doctorId;
		this.ejectTotalTicks = Math.max(1, holdTicks);
		this.ejectProgressTicks = 0;
		return true;
	}

	public void cancelEject() {
		this.ejectingDoctorId = null;
		this.ejectProgressTicks = 0;
	}

	/**
	 * Applies Doctor Wailing Scream block.
	 * Returns true if the block was applied (and true even if it refreshed an existing block).
	 * Has ZERO effect once FLYING or DEPARTED begins!
	 */
	public boolean applyScreamBlock(int blockTicks) {
		if (this.phase == Phase.FLYING || this.phase == Phase.DEPARTED) {
			return false;
		}
		this.screamBlockTicks = Math.max(1, blockTicks);
		if (this.phase == Phase.COUNTDOWN) {
			// Cancel active takeoff countdown back to BOARDING (passengers stay seated)
			this.countdownTicks = 0;
			this.phase = this.passengers.isEmpty() ? Phase.READY : Phase.BOARDING;
		}
		return true;
	}

	public record TickResult(
			List<UUID> ejectedPassengers,
			boolean takeoffStarted,
			List<UUID> escapedPassengers
	) {
		public static final TickResult NONE = new TickResult(List.of(), false, List.of());
	}

	public TickResult tick(int flyDurationTicks) {
		if (this.screamBlockTicks > 0) {
			this.screamBlockTicks--;
		}

		// Doctor eject hold (strictly allowed only in BOARDING with >=1 passenger)
		if (this.ejectingDoctorId != null) {
			if (this.phase != Phase.BOARDING || this.passengers.isEmpty()) {
				cancelEject();
			} else {
				this.ejectProgressTicks++;
				if (this.ejectProgressTicks >= this.ejectTotalTicks) {
					List<UUID> ejected = new ArrayList<>(this.passengers);
					this.passengers.clear();
					this.phase = Phase.READY;
					cancelEject();
					return new TickResult(ejected, false, List.of());
				}
			}
		}

		if (this.phase == Phase.COUNTDOWN) {
			this.countdownTicks--;
			if (this.countdownTicks <= 0) {
				this.countdownTicks = 0;
				this.flyTotalTicks = Math.max(1, flyDurationTicks);
				this.flyTicks = this.flyTotalTicks;
				this.phase = Phase.FLYING;
				cancelEject();
				return new TickResult(List.of(), true, List.of());
			}
		} else if (this.phase == Phase.FLYING) {
			this.flyTicks--;
			if (this.flyTicks <= 0) {
				this.flyTicks = 0;
				this.phase = Phase.DEPARTED;
				List<UUID> escaped = new ArrayList<>(this.passengers);
				this.passengers.clear();
				return new TickResult(List.of(), false, escaped);
			}
		}

		return TickResult.NONE;
	}
}
