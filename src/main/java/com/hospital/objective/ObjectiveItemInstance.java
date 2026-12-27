package com.hospital.objective;

import java.util.UUID;

/**
 * Immutable objective item instance carried inside a Survivor's 3-slot inventory
 * or resting flat on the floor.
 */
public record ObjectiveItemInstance(
		UUID instanceId,
		ObjectiveItemType type,
		String targetRoomId,
		String displayKey,
		String displayArg,
		int charges,
		int maxCharges
) {
	public ObjectiveItemInstance(
			UUID instanceId,
			ObjectiveItemType type,
			String targetRoomId,
			String displayKey,
			String displayArg
	) {
		this(instanceId, type, targetRoomId, displayKey, displayArg, 0, 0);
	}

	public ObjectiveItemInstance {
		if (instanceId == null) {
			instanceId = UUID.randomUUID();
		}
		if (targetRoomId == null) {
			targetRoomId = "";
		}
		if (displayKey == null) {
			displayKey = type == null ? "" : type.getTranslationKey();
		}
		if (displayArg == null) {
			displayArg = "";
		}
		if (maxCharges < 0) {
			maxCharges = 0;
		}
		if (charges < 0) {
			charges = 0;
		}
		if (maxCharges > 0 && charges > maxCharges) {
			charges = maxCharges;
		}
	}

	public static ObjectiveItemInstance create(ObjectiveItemType type) {
		int def = type == null ? 0 : type.getDefaultMaxCharges();
		return new ObjectiveItemInstance(
				UUID.randomUUID(),
				type,
				"",
				type == null ? "" : type.getTranslationKey(),
				"",
				def,
				def
		);
	}

	public static ObjectiveItemInstance createWithCharges(ObjectiveItemType type, int charges, int maxCharges) {
		int safeMax = Math.max(0, maxCharges);
		int safeCharges = Math.max(0, safeMax > 0 ? Math.min(charges, safeMax) : charges);
		return new ObjectiveItemInstance(
				UUID.randomUUID(),
				type,
				"",
				type == null ? "" : type.getTranslationKey(),
				"",
				safeCharges,
				safeMax
		);
	}

	public ObjectiveItemInstance withCharges(int nextCharges) {
		int safe = Math.max(0, this.maxCharges > 0 ? Math.min(nextCharges, this.maxCharges) : nextCharges);
		return new ObjectiveItemInstance(
				this.instanceId,
				this.type,
				this.targetRoomId,
				this.displayKey,
				this.displayArg,
				safe,
				this.maxCharges
		);
	}

	public static ObjectiveItemInstance createRoomKey(String roomId, String roomLabel) {
		return new ObjectiveItemInstance(
				UUID.randomUUID(),
				ObjectiveItemType.KEY_ROOM,
				roomId == null ? "" : roomId,
				"item.hospital.key_room_named",
				roomLabel == null ? roomId : roomLabel,
				0,
				0
		);
	}

	public boolean unlocksGroup(String groupId) {
		if (groupId == null || groupId.isEmpty()) {
			return false;
		}
		return switch (this.type) {
			case KEY_BASEMENT -> "ZONE_BASEMENT".equals(groupId);
			case KEY_ROOF -> "ZONE_ROOF".equals(groupId);
			case KEY_ROOM -> !this.targetRoomId.isEmpty() && this.targetRoomId.equals(groupId);
			default -> false;
		};
	}
}
