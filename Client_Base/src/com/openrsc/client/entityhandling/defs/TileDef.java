package com.openrsc.client.entityhandling.defs;

public class TileDef {
	public static final int BLENDED_COLOUR = 6;
	public static final int FEATHERED_TEXTURE = 7;

	public int colour;
	private int tileValue;
	private int objectType;
	private int featherNeighborTexture = -1;
	private int featherNeighborRgb = -1;
	private boolean featherEdges;
	private String edgeVariant = "";
	private String surfaceName = "";
	private boolean shallowWater;
	private int mixTexture = -1;
	private int mixAmount;

	/** The second water material and its share of the surface, from 0 through 255. */
	public TileDef(int colour, int tileValue, int objectType, String name, int mixTexture, int mixAmount) {
		this(colour, tileValue, objectType);
		this.surfaceName = name;
		this.shallowWater = objectType == 0;
		this.mixTexture = mixTexture;
		this.mixAmount = mixAmount;
	}

	public int getMixTexture() { return mixTexture; }
	public int getMixAmount() { return mixAmount; }

	/** Walkable continuous water. Keep the original deep and legacy water definitions intact. */
	public TileDef(int colour, String shallowWaterName) {
		this(colour, 3, 0);
		this.surfaceName = shallowWaterName;
		this.shallowWater = true;
	}

	public String getSurfaceName() { return surfaceName; }
	public boolean isShallowWater() { return shallowWater; }

	/** Optional editor family, placement mode and NESW binding mask. */
	public TileDef(int colour, int tileValue, int objectType, String edgeVariant) {
		this(colour, tileValue, objectType);
		this.edgeVariant = edgeVariant;
	}

	public String getEdgeVariant() { return edgeVariant; }

	public TileDef(int colour, int tileValue, int objectType) {
		this.colour = colour;
		this.tileValue = tileValue;
		this.objectType = objectType;
	}

	public TileDef(int colour, int tileValue, int objectType, int featherNeighborTexture, int featherNeighborRgb) {
		this(colour, tileValue, objectType);
		this.featherNeighborTexture = featherNeighborTexture;
		this.featherNeighborRgb = featherNeighborRgb;
	}

	public TileDef(int colour, int tileValue, int objectType, boolean featherEdges) {
		this(colour, tileValue, objectType);
		this.featherEdges = featherEdges;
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

	public int getFeatherNeighborTexture() {
		return featherNeighborTexture;
	}

	public int getFeatherNeighborRgb() {
		return featherNeighborRgb;
	}

	public boolean getFeatherEdges() {
		return featherEdges;
	}

	public boolean isBlendedColour() {
		return tileValue == BLENDED_COLOUR && colour < 0;
	}

	public boolean isFeatheredTexture() {
		return (tileValue == FEATHERED_TEXTURE || tileValue == 2 && featherEdges)
			&& colour >= 0 && colour <= 65535;
	}
}
