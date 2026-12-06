package com.openrsc.client.entityhandling.defs;

public class TileDef {
	public static final int BLENDED_COLOUR = 6;
	public static final int FEATHERED_TEXTURE = 7;

	public int colour;
	private int tileValue;
	private int objectType;

	public TileDef(int colour, int tileValue, int objectType) {
		this.colour = colour;
		this.tileValue = tileValue;
		this.objectType = objectType;
	}

	public int getColour() {
		return colour;
	}

	public int getTileValue() {
		return tileValue;
	}

	public int getObjectType() {
		return objectType;
	}

	public boolean isBlendedColour() {
		return tileValue == BLENDED_COLOUR && colour < 0;
	}

	public boolean isFeatheredTexture() {
		return tileValue == FEATHERED_TEXTURE && colour >= 0 && colour <= 65535;
	}
}
