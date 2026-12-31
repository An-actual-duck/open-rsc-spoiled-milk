package com.openrsc.server.content.npccombat;

import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.SpellDamages;
import com.openrsc.server.constants.Spells;
import com.openrsc.server.event.rsc.impl.combat.CombatFormula;
import com.openrsc.server.model.combat.AttackCommitment;
import com.openrsc.server.model.combat.AttackRoll;
import com.openrsc.server.model.combat.ProjectileLaunchSpecification;
import com.openrsc.server.model.entity.EntityType;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.npc.NpcMagicElement;
import com.openrsc.server.net.rsc.handlers.SpellClassification;

/** The NPC catalog rolls one element per committed cast. Each rank knows one spell per element. */
public final class MysticSpells {
    private MysticSpells() {}

    public static Spells select(Npc caster, NpcMagicElement element) {
        if (!caster.getConfig().WANT_MYWORLD) return null;
        int id = caster.getID();
        if (id == NpcId.APPRENTICE_MYSTIC.id()) {
            if (element == NpcMagicElement.AIR) return Spells.WIND_BOLT;
            if (element == NpcMagicElement.THUNDER) return Spells.THUNDER_BALL;
        } else if (id == NpcId.LEARNED_MYSTIC.id()) {
            if (element == NpcMagicElement.EARTH) return Spells.EARTH_BLAST;
            if (element == NpcMagicElement.WATER) return Spells.WATER_BOLT;
            if (element == NpcMagicElement.ACID) return Spells.ACID_FROG;
        } else if (id == NpcId.ENLIGHTENED_MYSTIC.id()) {
            if (element == NpcMagicElement.FIRE) return Spells.FIRE_WAVE;
            if (element == NpcMagicElement.ICE) return Spells.ICE_CRYSTAL;
            if (element == NpcMagicElement.THUNDER) return Spells.THUNDER_STRIKE;
        } else return null;
        throw new IllegalArgumentException("Unmapped Mystic element " + id + "/" + element);
    }

    public static ProjectileLaunchSpecification launch(Npc caster, Mob target, NpcMagicElement element,
                                                        AttackCommitment attack) {
        Spells spell = select(caster, element);
        if (spell == null) return null;
        double power = caster.getWorld().getServer().getConstants().getSpellDamages().getSpellDamage(
            spell, target.isPlayer() ? EntityType.PLAYER : EntityType.NPC, SpellDamages.MagicType.MODERNMAGIC);
        AttackRoll roll = attack.isSuppressed() ? AttackRoll.normal(0)
            : CombatFormula.rollMagicDamage(caster, target, power, SpellClassification.getSpellDamageCapPercent(spell));
        int effect = SpellClassification.getSpellImpactEffect(spell);
        return ProjectileLaunchSpecification.builder(ProjectileLaunchSpecification.Producer.NPC_MAGIC, roll.getDamage(), 1)
            .chase(true).magicElement(element).elementalImpact(SpellClassification.impact(spell))
            .presentation(SpellClassification.getSpellProjectileVisual(spell), effect,
                SpellClassification.shouldShowSpellProjectile(spell, effect))
            .attackCommitment(attack).attackRoll(roll).build();
    }
}
