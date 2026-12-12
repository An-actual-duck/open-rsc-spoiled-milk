package com.openrsc.server.combat;

public final class DragonArmorAfflictionFixture {
	public static void main(String[] args) throws Exception {
		try (CurrentCombatHarness h = new CurrentCombatHarness()) {
			CurrentCombatKingBlackDragonBreathProcCharacterization.kingBlackDragonBreathPolicies(h);
			CurrentCombatElderGreenArmorProcCharacterization.elderGreenArmorTriggerPolicies(h);
			CurrentCombatOwnedDamageCharacterization.kingBlackDragonSetProfile(h);
			CurrentCombatHitSplatSourceCharacterization.sourceColors(h);
			CurrentCombatDotLifecycleCharacterization.elderBurnSourceAvailability(h);
			CurrentCombatDotLifecycleCharacterization.elderBurnTypedTargetStateAndLifecycle(h);
		}
		System.out.println("PASS Dragon armor acid, poison, Burn I, combustion and ownership");
	}
}
