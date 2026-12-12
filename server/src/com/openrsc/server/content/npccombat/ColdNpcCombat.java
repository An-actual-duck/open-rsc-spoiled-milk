package com.openrsc.server.content.npccombat;

import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.npc.NpcMagicElement;

/** Cold is independent of species and the element of the NPC's own attacks. */
public final class ColdNpcCombat {
	public static final int ICE_FIEND = 893;

	private ColdNpcCombat() {}

	public static int adjust(Npc target, NpcMagicElement element, int damage) {
		if (damage <= 0 || element == null || element == NpcMagicElement.NONE) return damage;
		NpcCombatDefinition definition = CanonicalNpcCombat.definition(target);
		if (definition == null || !definition.tags().contains("cold")) return damage;
		int adjustment = (int) ((damage + 5L) / 10L);
		switch (element) {
			case FIRE:
			case THUNDER:
				return damage + adjustment;
			case WATER:
			case ICE:
				return damage - adjustment;
			default:
				return damage;
		}
	}
}
