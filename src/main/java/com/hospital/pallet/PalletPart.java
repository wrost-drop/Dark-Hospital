package com.hospital.pallet;

import net.minecraft.util.StringRepresentable;

public enum PalletPart implements StringRepresentable {
	LEFT("left"),
	CENTER("center"),
	RIGHT("right");

	private final String name;

	PalletPart(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return this.name;
	}
}
