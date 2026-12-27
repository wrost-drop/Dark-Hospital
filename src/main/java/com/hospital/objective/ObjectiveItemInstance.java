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
		String displayArg
) {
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
	}

	public static ObjectiveItemInstance create(ObjectiveItemType type) {
		return new ObjectiveItemInstance(UUID.randomUUID(), type, "", type.getTranslationKey(), "");
	}

	public static ObjectiveItemInstance createRoomKey(String roomId, String roomLabel) {
		return new ObjectiveItemInstance(
				UUID.randomUUID(),
				ObjectiveItemType.KEY_ROOM,
				roomId == null ? "" : roomId,
				"item.hospital.key_room_named",
				roomLabel == null ? roomId : roomLabel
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
