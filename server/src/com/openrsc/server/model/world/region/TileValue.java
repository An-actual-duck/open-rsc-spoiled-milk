package com.openrsc.server.model.world.region;

import com.openrsc.server.util.rsc.CollisionFlag;
import java.util.Arrays;

public class TileValue {
	private static final int VOID_OVERLAY_ID = 10;

	// Blended clear water mirrors original water. Swamp water still permits projectiles.
	private static final int BLENDED_CLEAR_WATER = 119;

	public static boolean blocksOverlayProjectile(int overlay) {
		int id = overlay & 255;
		return id == 2 || id == BLENDED_CLEAR_WATER || id == 11;
	}

	public byte traversalMask = CollisionFlag.FULL_BLOCK;
	public short diagWallVal = 0;
	public byte horizontalWallVal = 0;
	public byte overlay = 0;
	public byte verticalWallVal = 0;
	public byte elevation = 0;
	public boolean projectileAllowed = false;
	public boolean originalProjectileAllowed = false;
	private boolean terrainBlocked = false;
	private int blockingSceneryCount = 0;
	private int bridgeDeckCount;
	private int terrainCollisionMask = 0;
	private final int[] dynamicCollisionCounts = new int[6];
	private boolean terrainOverlayProjectileBlocked = false;
	private int terrainWallProjectileCount = 0;
	private int dynamicProjectileCount = 0;
	private boolean terrainInitialized = false;
	private final int[] combatProjectileCollisionCounts = new int[7];
	private final int[] enemyProjectileFenceCollisionCounts = new int[7];

	public TileValue() {
	}

	TileValue(
		final byte traversalMask,
		final short diagWallVal,
		final byte horizontalWallVal,
		final byte overlay,
		final byte verticalWallVal,
		final byte elevation,
		final boolean projectileAllowed,
		final boolean originalProjectileAllowed,
		final boolean terrainBlocked,
		final int blockingSceneryCount,
		final int terrainCollisionMask,
		final int[] dynamicCollisionCounts,
		final boolean terrainOverlayProjectileBlocked,
		final int terrainWallProjectileCount,
		final int dynamicProjectileCount) {
		if (dynamicCollisionCounts == null
			|| dynamicCollisionCounts.length != this.dynamicCollisionCounts.length) {
			throw new IllegalArgumentException(
				"Dynamic collision state must contain exactly "
					+ this.dynamicCollisionCounts.length + " counters");
		}
		this.traversalMask = traversalMask;
		this.diagWallVal = diagWallVal;
		this.horizontalWallVal = horizontalWallVal;
		this.overlay = overlay;
		this.verticalWallVal = verticalWallVal;
		this.elevation = elevation;
		this.projectileAllowed = projectileAllowed;
		this.originalProjectileAllowed = originalProjectileAllowed;
		this.terrainBlocked = terrainBlocked;
		this.blockingSceneryCount = blockingSceneryCount;
		this.terrainCollisionMask = terrainCollisionMask;
		System.arraycopy(
			dynamicCollisionCounts, 0, this.dynamicCollisionCounts, 0,
			dynamicCollisionCounts.length);
		this.terrainOverlayProjectileBlocked = terrainOverlayProjectileBlocked;
		this.terrainWallProjectileCount = terrainWallProjectileCount;
		this.dynamicProjectileCount = dynamicProjectileCount;
	}

	public TileValue copy() {
		TileValue copy = new TileValue();
		copy.traversalMask = traversalMask;
		copy.diagWallVal = diagWallVal;
		copy.horizontalWallVal = horizontalWallVal;
		copy.overlay = overlay;
		copy.verticalWallVal = verticalWallVal;
		copy.elevation = elevation;
		copy.projectileAllowed = projectileAllowed;
		copy.originalProjectileAllowed = originalProjectileAllowed;
		copy.terrainBlocked = terrainBlocked;
		copy.blockingSceneryCount = blockingSceneryCount;
		copy.bridgeDeckCount = bridgeDeckCount;
		copy.terrainCollisionMask = terrainCollisionMask;
		System.arraycopy(dynamicCollisionCounts, 0, copy.dynamicCollisionCounts, 0, dynamicCollisionCounts.length);
		copy.terrainOverlayProjectileBlocked = terrainOverlayProjectileBlocked;
		copy.terrainWallProjectileCount = terrainWallProjectileCount;
		copy.dynamicProjectileCount = dynamicProjectileCount;
		copy.terrainInitialized = terrainInitialized;
		System.arraycopy(combatProjectileCollisionCounts, 0, copy.combatProjectileCollisionCounts, 0,
			combatProjectileCollisionCounts.length);
		System.arraycopy(enemyProjectileFenceCollisionCounts, 0, copy.enemyProjectileFenceCollisionCounts, 0,
			enemyProjectileFenceCollisionCounts.length);
		return copy;
	}

	public void initializeTerrainCollision(){terrainInitialized=true;traversalMask=(byte)terrainCollisionMask;refreshFullBlock();refreshProjectile();}
	public void addTerrainCollision(int flags){terrainCollisionMask|=flags;refreshCollisionFlags(flags);}
	public void removeTerrainCollision(int flags){terrainCollisionMask&=~flags;refreshCollisionFlags(flags);}
	public void addDynamicCollision(int flags){for(int bit=0;bit<dynamicCollisionCounts.length;bit++)if((flags&(1<<bit))!=0)dynamicCollisionCounts[bit]++;refreshCollisionFlags(flags);}
	public void removeDynamicCollision(int flags){for(int bit=0;bit<dynamicCollisionCounts.length;bit++)if((flags&(1<<bit))!=0&&dynamicCollisionCounts[bit]>0)dynamicCollisionCounts[bit]--;refreshCollisionFlags(flags);}
	private void refreshCollisionFlags(int flags){for(int bit=0;bit<dynamicCollisionCounts.length;bit++){int flag=1<<bit;if((flags&flag)==0)continue;if((terrainCollisionMask&flag)!=0||dynamicCollisionCounts[bit]>0)traversalMask|=flag;else traversalMask&=~flag;}}

	public void setTerrainBlocked(boolean blocked) {
		terrainBlocked=blocked;
		refreshFullBlock();
	}
	public boolean isTerrainBlocked(){return terrainBlocked;}
	public void addBlockingScenery(){blockingSceneryCount++;refreshFullBlock();}
	public void removeBlockingScenery(){if(blockingSceneryCount>0)blockingSceneryCount--;refreshFullBlock();}
	public int getBlockingSceneryCount(){return blockingSceneryCount;}
	public int getTerrainCollisionMask(){return terrainCollisionMask;}
	public int[] getDynamicCollisionCounts(){return Arrays.copyOf(dynamicCollisionCounts,dynamicCollisionCounts.length);}
	public boolean isTerrainOverlayProjectileBlocked(){return terrainOverlayProjectileBlocked;}
	public int getTerrainWallProjectileCount(){return terrainWallProjectileCount;}
	public int getDynamicProjectileCount(){return dynamicProjectileCount;}
	boolean hasCollisionProductState() {
		if (terrainBlocked || blockingSceneryCount > 0 || bridgeDeckCount > 0
			|| terrainCollisionMask != 0 || terrainOverlayProjectileBlocked
			|| terrainWallProjectileCount > 0 || dynamicProjectileCount > 0) {
			return true;
		}
		for (int count : dynamicCollisionCounts) {
			if (count > 0) {
				return true;
			}
		}
		for (int count : combatProjectileCollisionCounts) {
			if (count > 0) {
				return true;
			}
		}
		for (int count : enemyProjectileFenceCollisionCounts) {
			if (count > 0) {
				return true;
			}
		}
		return false;
	}
	public void setTerrainOverlayProjectileBlocked(boolean blocked){terrainOverlayProjectileBlocked=blocked;refreshProjectile();}
	public void addTerrainWallProjectileBlock(){terrainWallProjectileCount++;refreshProjectile();}
	public void removeTerrainWallProjectileBlock(){if(terrainWallProjectileCount>0)terrainWallProjectileCount--;refreshProjectile();}
	public void addDynamicProjectileBlock(){dynamicProjectileCount++;refreshProjectile();}
	public void removeDynamicProjectileBlock(){if(dynamicProjectileCount>0)dynamicProjectileCount--;refreshProjectile();}
	public void addCombatProjectileCollision(int flags){for(int bit=0;bit<combatProjectileCollisionCounts.length;bit++)if((flags&(1<<bit))!=0)combatProjectileCollisionCounts[bit]++;}
	public void removeCombatProjectileCollision(int flags){for(int bit=0;bit<combatProjectileCollisionCounts.length;bit++)if((flags&(1<<bit))!=0&&combatProjectileCollisionCounts[bit]>0)combatProjectileCollisionCounts[bit]--;}
	public int getCombatProjectileCollisionMask(){
		int mask=0;
		for(int bit=0;bit<combatProjectileCollisionCounts.length;bit++)if(combatProjectileCollisionCounts[bit]>0)mask|=1<<bit;
		if(!terrainInitialized||(overlay&0xff)==VOID_OVERLAY_ID)mask|=CollisionFlag.FULL_BLOCK_C;
		return mask;
	}
	public void addEnemyProjectileFenceCollision(int flags) {
		for (int bit = 0; bit < enemyProjectileFenceCollisionCounts.length; bit++) {
			if ((flags & (1 << bit)) != 0) {
				enemyProjectileFenceCollisionCounts[bit]++;
			}
		}
	}
	public void removeEnemyProjectileFenceCollision(int flags) {
		for (int bit = 0; bit < enemyProjectileFenceCollisionCounts.length; bit++) {
			if ((flags & (1 << bit)) != 0
					&& enemyProjectileFenceCollisionCounts[bit] > 0) {
				enemyProjectileFenceCollisionCounts[bit]--;
			}
		}
	}
	public int getEnemyProjectileCollisionMask() {
		int mask = getCombatProjectileCollisionMask();
		for (int bit = 0; bit < enemyProjectileFenceCollisionCounts.length; bit++) {
			if (enemyProjectileFenceCollisionCounts[bit] > 0) {
				mask |= 1 << bit;
			}
		}
		return mask;
	}
	private void refreshProjectile(){originalProjectileAllowed=terrainOverlayProjectileBlocked||terrainWallProjectileCount>0;projectileAllowed=originalProjectileAllowed||dynamicProjectileCount>0;}
	public void addBridgeDeck() { bridgeDeckCount++; refreshFullBlock(); }
	public void removeBridgeDeck() { if (bridgeDeckCount > 0) bridgeDeckCount--; refreshFullBlock(); }

	private void refreshFullBlock(){
		// Only ordinary water (including its packed marker) may be crossed.
		boolean bridged = bridgeDeckCount > 0 && (overlay == 2 || overlay == BLENDED_CLEAR_WATER || (overlay & 255) == 250);
		if((terrainBlocked && !bridged) || blockingSceneryCount>0)traversalMask|=CollisionFlag.FULL_BLOCK_C;
		else traversalMask&=~CollisionFlag.FULL_BLOCK_C;
	}

	@Override
	public String toString() {
		return "TileValue{" +
			"traversalMask=" + traversalMask +
			", diagWallVal=" + diagWallVal +
			", horizontalWallVal=" + horizontalWallVal +
			", overlay=" + overlay +
			", verticalWallVal=" + verticalWallVal +
			", elevation=" + elevation +
			", projectileAllowed=" + projectileAllowed +
			", originalProjectileAllowed=" + originalProjectileAllowed +
				", terrainBlocked=" + terrainBlocked +
				", blockingSceneryCount=" + blockingSceneryCount +
				", terrainCollisionMask=" + terrainCollisionMask +
				", dynamicCollisionCounts=" + Arrays.toString(dynamicCollisionCounts) +
				", terrainInitialized=" + terrainInitialized +
				", combatProjectileCollisionCounts=" + Arrays.toString(combatProjectileCollisionCounts) +
				", enemyProjectileFenceCollisionCounts=" + Arrays.toString(enemyProjectileFenceCollisionCounts) +
				'}';
	}

	public boolean equals(final TileValue other) {
		return 	this.traversalMask == other.traversalMask &&
				this.diagWallVal == other.diagWallVal &&
				this.horizontalWallVal == other.horizontalWallVal &&
				this.overlay == other.overlay &&
				this.verticalWallVal == other.verticalWallVal &&
				this.elevation == other.elevation &&
				this.projectileAllowed == other.projectileAllowed &&
				this.originalProjectileAllowed == other.originalProjectileAllowed &&
				this.terrainBlocked == other.terrainBlocked &&
				this.bridgeDeckCount == other.bridgeDeckCount &&
					this.blockingSceneryCount == other.blockingSceneryCount &&
					this.terrainCollisionMask == other.terrainCollisionMask &&
					Arrays.equals(this.dynamicCollisionCounts,other.dynamicCollisionCounts) &&
					this.terrainOverlayProjectileBlocked == other.terrainOverlayProjectileBlocked &&
					this.terrainWallProjectileCount == other.terrainWallProjectileCount &&
					this.dynamicProjectileCount == other.dynamicProjectileCount &&
					this.terrainInitialized == other.terrainInitialized &&
					Arrays.equals(this.combatProjectileCollisionCounts,other.combatProjectileCollisionCounts) &&
					Arrays.equals(this.enemyProjectileFenceCollisionCounts,other.enemyProjectileFenceCollisionCounts);
	}
}
