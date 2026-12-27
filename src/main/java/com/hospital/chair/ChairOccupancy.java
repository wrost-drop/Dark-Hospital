package com.hospital.chair;

import net.minecraft.util.StringRepresentable;

public enum ChairOccupancy implements StringRepresentable {
	FREE("free"),
	OCCUPIED_ALIVE("occupied_alive"),
	OCCUPIED_CORPSE("occupied_corpse"),
	DISSOLVING("dissolving");

	private final String name;

	ChairOccupancy(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return this.name;
	}

	public static ChairOccupancy fromName(String raw) {
		for (ChairOccupancy occ : values()) {
			if (occ.name.equalsIgnoreCase(raw) || occ.name().equalsIgnoreCase(raw)) {
				return occ;
			}
		}
		return FREE;
	}
}
