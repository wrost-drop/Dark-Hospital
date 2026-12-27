package com.hospital.chair;

import net.minecraft.util.StringRepresentable;

public enum ChairPart implements StringRepresentable {
	BASE("base"),
	TOP("top");

	private final String name;

	ChairPart(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return this.name;
	}
}
