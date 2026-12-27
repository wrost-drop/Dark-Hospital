package com.hospital.pallet;

import net.minecraft.util.StringRepresentable;

public enum PalletState implements StringRepresentable {
	UPRIGHT("upright"),
	DROPPED("dropped"),
	BROKEN("broken");

	private final String name;

	PalletState(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return this.name;
	}
}
