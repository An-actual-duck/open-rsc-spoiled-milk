package com.openrsc.interfaces.misc;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import orsc.SkillGuideWindow;

final class LeatherGuideTopics {
	private LeatherGuideTopics() {
	}

	static void append(Map<String, List<SkillGuideWindow.Article>> topics) {
		if (topics.remove("More info") == null) {
			return;
		}
		SkillGuideTopics.page(topics, "Making armor",
			new SkillGuideWindow.Article("From hide to armor", Arrays.asList(
				"Take raw hides or carapaces to a tanning rack. Use a needle on the treated material with thread in your inventory to open the crafting window. Each piece shows its material cost before you make it.",
				"Leather armor shares its source creature's defensive strengths and weaknesses. Wearing leather lowers your Magic Power. Open Set bonuses to compare the full sets.")));

		List<SkillGuideWindow.Article> bonuses = new ArrayList<>();
		bonuses.add(new SkillGuideWindow.Article("Wearing a full set", Collections.singletonList(
			"Equip the matching coif, cuirass, chaps, gloves and boots to activate the set bonus.")));
		add(bonuses, "Cow hide", "Hardy adds 5 to your maximum Hits.");
		add(bonuses, "Goblin hide", "Goblin's Tenacity can let you survive a lethal hit with 1 Hit remaining.");
		add(bonuses, "Unicorn hide", "Divine adds 10 to your Prayer point capacity.");
		add(bonuses, "Bear hide", "Bear's Maul splits a melee attack into two smaller hits.");
		add(bonuses, "Black unicorn hide",
			"Earn more Devotion from offerings. Burying bones or scattering ashes can also restore Hits.");
		add(bonuses, "Scorpion carapace", "Poison wears off faster while you wear the full set.");
		add(bonuses, "Giant frog hide", "Sticky Skin can delay an enemy's next attack when they damage you directly.");
		add(bonuses, "Wolf hide", "An invulnerable spirit wolf attacks your target.");
		add(bonuses, "Spider carapace", "Poison wears off faster than with Scorpion carapace.");
		add(bonuses, "Baby dragon hide", "Blow Smoke can make an enemy's next few attacks less accurate.");
		add(bonuses, "Ugthanki hide", "Storage Hump makes food heal 20% more.");
		add(bonuses, "Magic spider carapace", "This is the strongest poison-cleansing carapace set.");
		add(bonuses, "Naga hide", "Cold Blooded reduces damage from fire and ice magic.");
		add(bonuses, "Demon hide", "Hell's Fire can deal extra fire damage and weaken an enemy's defenses.");
		add(bonuses, "Terror dog hide", "Ferocious splits melee attacks into two hits, each stronger than Bear's Maul.");
		add(bonuses, "Ice Fiend hide", "Frostbite grants 10% more direct damage against Slowed targets. The Ice Fiend's Claw can replace the gloves.");
		add(bonuses, "Bloodveld hide", "Restore 1 Hit each time you deal damage. Your poison and summons can also trigger this.");
		add(bonuses, "Hellhound hide", "An invulnerable spirit hellhound attacks your target and can trigger Hell's Fire.");
		add(bonuses, "Dark beast hide",
			"Taking direct damage builds an electrical charge. A full charge releases a thunder strike around you.");
		add(bonuses, "Blue dragon hide", "Icy Dragon Breath can deal extra damage and lower an enemy's maximum hit.");
		add(bonuses, "Green dragon hide", "Terra Dragon Breath can deal extra damage and slow an enemy's attacks.");
		add(bonuses, "Red dragon hide", "Fiery Dragon Breath can deal extra damage and weaken an enemy's defenses.");
		add(bonuses, "Black demon hide", "Hell's Blaze deals more fire damage and weakens defenses more than Hell's Fire.");
		add(bonuses, "Black dragon hide", "Poisonous Dragon Breath can deal extra damage and inflict strong poison.");
		add(bonuses, "King black dragon hide",
			"Full KBD-hide set: 40% chance to deal 0-10 acid damage and apply 20 poison power (max 40). Poison ticks 10% faster until cured.");
		add(bonuses, "Balrog hide", "Hell's Inferno can deal extra fire damage, weaken the target's defenses and hit nearby enemies.");
		add(bonuses, "Elder green dragon hide",
			"Adjacent attackers suffer Burn I, even if they hit zero. Burn I hits for 1 damage three times over about 4 seconds. Each extra source adds one level, up to Burn VI. Burn loses a level every three hits. Reapplying it restores its peak. The set reduces damage from burning attackers by 20%. Each nearby burn tick has a 5% chance to deal 0-5 damage to the burning enemy and foes within one tile of it.");
		add(bonuses, "Mystic Blue Dragon hide",
			"Resist movement locks and Slow, including Slayer effects. Enemies within two tiles suffer Slow I. Each damaging hit has a 10% chance to strike that enemy for 5–20 extra non-magic damage.");
		topics.put("Set bonuses", bonuses);
	}

	private static void add(List<SkillGuideWindow.Article> bonuses, String title, String description) {
		bonuses.add(new SkillGuideWindow.Article(title, Collections.singletonList(description)));
	}
}
