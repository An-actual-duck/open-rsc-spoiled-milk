package com.openrsc.server.net.rsc.handlers;

import com.openrsc.server.constants.Spells;
import com.openrsc.server.content.ElementalImpact;
import com.openrsc.server.model.combat.ProjectileLaunchSpecification;
import java.util.HashSet;
import java.util.Set;

/** Production classification and launch snapshot for every spell. */
public final class ElementalImpactMappingFixture {
    public static void main(String[] args) {
        Set<String> entries = new HashSet<>();
        for (Spells spell : Spells.values()) {
            ElementalImpact effect = SpellClassification.impact(spell);
            if (effect == null) continue;
            if (!entries.add(effect.element.name()+effect.tier))
                throw new AssertionError("Duplicate spell tier " + spell);
            ProjectileLaunchSpecification launch = ProjectileLaunchSpecification.builder(
                ProjectileLaunchSpecification.Producer.PLAYER_MAGIC,10,1)
                .elementalDebuffs(5,5,5,5).dualElementProcs(10,10,0,10).elementalImpact(effect).build();
            if (launch.getElementalImpact()!=effect || launch.getStartleProcChancePercent()!=0
                || launch.getAcidPoisonPower()!=0 || launch.getSplinterProcChancePercent()!=0
                || launch.getWindAccuracyDebuffPercent()!=0 || launch.getWaterMaxHitDebuffPercent()!=0
                || launch.getFireDefenseDebuffPercent()!=0 || launch.getEarthAttackSpeedDebuffPercent()!=0)
                throw new AssertionError("Legacy effect leaked into "+spell);
        }
        if (entries.size()!=25 || SpellClassification.impact(Spells.ICE_CRYSTAL)!=null
            || SpellClassification.getFrostbiteProcChancePercent(Spells.ICE_CRYSTAL)!=25)
            throw new AssertionError(entries.toString());
        System.out.println("PASS all 25 spell identities, legacy effect isolation and Ice");
    }
}
