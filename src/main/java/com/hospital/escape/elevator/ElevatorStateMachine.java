package com.hospital.escape.elevator;

/**
 * Pure-Java state machine for both independent Elevators (WEST & EAST) and shared power (T1 Fuse + T2 Board).
 */
public final class ElevatorStateMachine {
	public enum Side {
		WEST, EAST
	}

	public enum Phase {
		IDLE_F2,
		MOVING_DOWN,
		IDLE_B1,
		MOVING_UP
	}

	private boolean fuseInserted = false;
	private boolean boardInserted = false;
	private boolean powerRestored = false;

	private final ElevatorUnit west = new ElevatorUnit();
	private final ElevatorUnit east = new ElevatorUnit();

	public static final class ElevatorUnit {
		boolean unlocked = false;
		Phase phase = Phase.IDLE_F2;
		int remainingTicks = 0;

		public boolean isUnlocked() {
			return this.unlocked;
		}

		public Phase getPhase() {
			return this.phase;
		}

		public int getRemainingTicks() {
			return this.remainingTicks;
		}

		public boolean isIdleAt(boolean f2) {
			return f2 ? this.phase == Phase.IDLE_F2 : this.phase == Phase.IDLE_B1;
		}

		public boolean isMoving() {
			return this.phase == Phase.MOVING_DOWN || this.phase == Phase.MOVING_UP;
		}

		void reset() {
			this.unlocked = false;
			this.phase = Phase.IDLE_F2;
			this.remainingTicks = 0;
		}
	}

	public void reset() {
		this.fuseInserted = false;
		this.boardInserted = false;
		this.powerRestored = false;
		this.west.reset();
		this.east.reset();
	}

	public boolean isFuseInserted() {
		return this.fuseInserted;
	}

	public boolean isBoardInserted() {
		return this.boardInserted;
	}

	public boolean isPowerRestored() {
		return this.powerRestored;
	}

	public ElevatorUnit unit(Side side) {
		return side == Side.WEST ? this.west : this.east;
	}

	/**
	 * @return true if BOTH fuse and circuit board are now installed (power just restored).
	 */
	public boolean insertFuse() {
		if (this.fuseInserted) {
			return false;
		}
		this.fuseInserted = true;
		return checkPowerRestored();
	}

	/**
	 * @return true if BOTH fuse and circuit board are now installed (power just restored).
	 */
	public boolean insertBoard() {
		if (this.boardInserted) {
			return false;
		}
		this.boardInserted = true;
		return checkPowerRestored();
	}

	private boolean checkPowerRestored() {
		if (!this.powerRestored && this.fuseInserted && this.boardInserted) {
			this.powerRestored = true;
			return true;
		}
		return false;
	}

	public boolean unlockElevator(Side side, boolean cardMatchesSide) {
		if (!this.powerRestored || !cardMatchesSide) {
			return false;
		}
		ElevatorUnit u = unit(side);
		if (u.unlocked) {
			return false;
		}
		u.unlocked = true;
		return true;
	}

	public void forceUnlockAll() {
		this.fuseInserted = true;
		this.boardInserted = true;
		this.powerRestored = true;
		this.west.unlocked = true;
		this.east.unlocked = true;
	}

	/**
	 * Starts a 10s ride if unlocked and idle at a different floor than targetF2.
	 * @return true if movement started
	 */
	public boolean startRide(Side side, boolean targetF2, int travelTicks) {
		ElevatorUnit u = unit(side);
		if (!u.unlocked || u.isMoving()) {
			return false;
		}
		if (targetF2 && u.phase == Phase.IDLE_B1) {
			u.phase = Phase.MOVING_UP;
			u.remainingTicks = Math.max(1, travelTicks);
			return true;
		}
		if (!targetF2 && u.phase == Phase.IDLE_F2) {
			u.phase = Phase.MOVING_DOWN;
			u.remainingTicks = Math.max(1, travelTicks);
			return true;
		}
		return false;
	}

	public record ArrivalEvent(Side side, boolean arrivedAtF2) {
	}

	/**
	 * Advances unit timer; returns ArrivalEvent on the exact arrival tick (null otherwise).
	 */
	public ArrivalEvent tickSide(Side side) {
		ElevatorUnit u = unit(side);
		if (!u.isMoving()) {
			return null;
		}
		u.remainingTicks--;
		if (u.remainingTicks <= 0) {
			u.remainingTicks = 0;
			if (u.phase == Phase.MOVING_DOWN) {
				u.phase = Phase.IDLE_B1;
				return new ArrivalEvent(side, false);
			}
			u.phase = Phase.IDLE_F2;
			return new ArrivalEvent(side, true);
		}
		return null;
	}
}
