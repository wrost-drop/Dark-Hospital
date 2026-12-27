package com.hospital.escape.sewer;

import com.hospital.objective.ObjectiveItemType;

/**
 * Pure-Java state machine enforcing the strict NEW Sewer escape barrier order:
 * 1. B1 Boards -> CROWBAR
 * 2. B2 Horizontal Metal Bar -> WIRE_CUTTERS
 * 3. B3 Hatch -> SCREWDRIVER
 * Tools are NOT consumed. Once B3 is cleared, the exit is permanently reusable for the match.
 */
public final class SewerStateMachine {
	public enum Stage {
		BOARDS(ObjectiveItemType.CROWBAR),
		METAL_BAR(ObjectiveItemType.WIRE_CUTTERS),
		HATCH(ObjectiveItemType.SCREWDRIVER);

		private final ObjectiveItemType requiredTool;

		Stage(ObjectiveItemType requiredTool) {
			this.requiredTool = requiredTool;
		}

		public ObjectiveItemType getRequiredTool() {
			return this.requiredTool;
		}
	}

	public enum InteractCheck {
		OK,
		ALREADY_CLEARED,
		OUT_OF_ORDER_NEED_BOARDS,
		OUT_OF_ORDER_NEED_BAR,
		MISSING_TOOL
	}

	private boolean boardsCleared = false;
	private boolean barCleared = false;
	private boolean hatchCleared = false;

	public void reset() {
		this.boardsCleared = false;
		this.barCleared = false;
		this.hatchCleared = false;
	}

	public boolean isBoardsCleared() {
		return this.boardsCleared;
	}

	public boolean isBarCleared() {
		return this.barCleared;
	}

	public boolean isHatchCleared() {
		return this.hatchCleared;
	}

	public boolean isExitOpen() {
		return this.hatchCleared;
	}

	public boolean isStageCleared(Stage stage) {
		return switch (stage) {
			case BOARDS -> this.boardsCleared;
			case METAL_BAR -> this.barCleared;
			case HATCH -> this.hatchCleared;
		};
	}

	public InteractCheck canInteract(Stage stage, boolean hasRequiredTool) {
		if (stage == null) {
			return InteractCheck.MISSING_TOOL;
		}
		if (isStageCleared(stage)) {
			return InteractCheck.ALREADY_CLEARED;
		}
		if (stage == Stage.METAL_BAR && !this.boardsCleared) {
			return InteractCheck.OUT_OF_ORDER_NEED_BOARDS;
		}
		if (stage == Stage.HATCH) {
			if (!this.boardsCleared) {
				return InteractCheck.OUT_OF_ORDER_NEED_BOARDS;
			}
			if (!this.barCleared) {
				return InteractCheck.OUT_OF_ORDER_NEED_BAR;
			}
		}
		return hasRequiredTool ? InteractCheck.OK : InteractCheck.MISSING_TOOL;
	}

	/**
	 * Marks stage cleared if order is satisfied. Returns true if exit just opened (HATCH cleared).
	 */
	public boolean completeStage(Stage stage) {
		if (canInteract(stage, true) != InteractCheck.OK) {
			return false;
		}
		switch (stage) {
			case BOARDS -> this.boardsCleared = true;
			case METAL_BAR -> this.barCleared = true;
			case HATCH -> {
				this.hatchCleared = true;
				return true;
			}
		}
		return false;
	}

	public void forceOpenAll() {
		this.boardsCleared = true;
		this.barCleared = true;
		this.hatchCleared = true;
	}
}
