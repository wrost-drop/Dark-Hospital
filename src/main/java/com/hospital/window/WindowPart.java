package com.hospital.window;

import net.minecraft.util.StringRepresentable;

public enum WindowPart implements StringRepresentable {
	LEFT("left"),
	RIGHT("right");

	private final String serializedName;

	WindowPart(String serializedName) {
		this.serializedName = serializedName;
	}

	@Override
	public String getSerializedName() {
		return this.serializedName;
	}
}
