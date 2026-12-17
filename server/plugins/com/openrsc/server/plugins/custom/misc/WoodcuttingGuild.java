package com.openrsc.server.plugins.custom.misc;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.constants.NpcId;
import com.openrsc.server.constants.Skill;
import com.openrsc.server.model.container.Item;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.plugins.triggers.TalkNpcTrigger;

import static com.openrsc.server.plugins.Functions.validatebankpin;
import static com.openrsc.server.plugins.Functions.walkThroughDoorway;
import static com.openrsc.server.plugins.RuneScript.*;

public class WoodcuttingGuild implements TalkNpcTrigger {
	private static final String ASK_ABOUT_FEE = "Is there any way I can stop having to pay this stupid fee?";
	private static final String ASK_OWNER = "Don't ask me, ask Mr. McGrubor.";
	private static final int ENTRY_LEVEL = 55;
	private static final int ENTRY_FEE = 1000;
	private static final int PASS_PRICE = 100_000;
	private static final String GUILD_PASS = "woodcutting_guild_pass";

	private static boolean hasPass(Player player) {
		return player.getCache().hasKey(GUILD_PASS);
	}

	private static boolean meetsLevel(Player player) {
		return player.getSkills().getLevel(Skill.WOODCUTTING.id()) >= ENTRY_LEVEL;
	}

	private static void offerPass(Player player) {
		if (!meetsLevel(player)) {
			npcsay("You'll need level " + ENTRY_LEVEL + " Woodcutting before we can make a deal.");
			return;
		}
		npcsay("For 100,000 coins, I'll take your name off the toll list for good.",
			"That covers the main gate only.",
			"My bank chest and private farm cost extra.");
		if (multi(false, "Pay 100,000 coins for permanent toll-free entry", "Maybe another time") != 0) return;

		// Commit the carried coins and receipt together, even if the menu was left open.
		synchronized (player.getEconomicStateLock()) {
			if (hasPass(player)) return;
			if (meetsLevel(player) && player.getCarriedItems().remove(new Item(ItemId.COINS.id(), PASS_PRICE)) != -1) {
				player.getCache().store(GUILD_PASS, true);
			}
		}
		if (hasPass(player)) {
			npcsay("It's settled. I'll tell the foresters to let you in for free.");
		} else if (!meetsLevel(player)) {
			npcsay("Come back at level " + ENTRY_LEVEL + " Woodcutting.");
		} else {
			npcsay("You'll need to bring me the full 100,000 coins.");
		}
	}

	private static void enterWithPass(Player player) {
		if (!meetsLevel(player)) {
			mes("You need level " + ENTRY_LEVEL + " Woodcutting to enter.");
			return;
		}
		walkThroughDoorway(player, 560, 472);
	}

	public static void frontGate(Player player) {
		if (hasPass(player)) {
			enterWithPass(player);
		} else if (ifnearvisnpc(NpcId.FORESTER_WOODCUTTING_GUILD.id())) {
			foresterDialogue(player);
		} else {
			mes("The gate is locked");
			delay(3);
			mes("The forester should be able to help you get in");
		}
	}

	private static void foresterDialogue(Player player) {
		npcsay("You need level " + ENTRY_LEVEL + " Woodcutting to enter",
			"The toll is " + ENTRY_FEE + " gold");
		int option = multi("Who does the money go to?",
			"Alright here you go",
			ASK_ABOUT_FEE,
			"No way");
		if (option == 0) {
			npcsay("This land is owned by Mr. McGrubor",
				"The money goes to him for its upkeep");
		} else if (option == 2) {
			npcsay(ASK_OWNER);
		} else if (option == 1) {
			if (!meetsLevel(player)) {
				npcsay("Keep your gold. Come back at level " + ENTRY_LEVEL + " Woodcutting.");
				return;
			}
			if (!ifheld(ItemId.COINS.id(), ENTRY_FEE)) {
				say("Oh dear I don't seem to have enough money");
				npcsay("Well then you aren't going in");
				return;
			}
			if (player.getCarriedItems().remove(new Item(ItemId.COINS.id(), ENTRY_FEE)) == -1) return;
			mes("You hand the gold to the forester", "The gate swings open and you walk through");
			walkThroughDoorway(player, 560, 472);
		}
	}

	private static void openBank(Player player) {
		if(validatebankpin(player, null)) {
			player.setAccessingBank(true);
			ActionSender.showBank(player);
		}
	}

	private static boolean takeFromBank(Player player) {
		if (player.getBank().countId(ItemId.COINS.id()) >= 1000) {
			player.getBank().remove(ItemId.COINS.id(), 1000, false);
			return true;
		}
		return false;
	}

	public static void mcGruborDialogue(Player player) {
		if (player.getAttribute("mcgrubor_bank", false)) {
			if (takeFromBank(player)) {
				mes("You open the bank chest and Mr. McGrubor takes his fee");
				delay(3);
				openBank(player);
			} else {
				mes("You don't have enough coins in your bank!");
				player.setAttribute("mcgrubor_bank", false);
			}
			return;
		}

		npcsay("If you want to use my chest it'll cost you",
			"I've gotta pay my workers to take the stuff over to the bank",
			"Plus a small convenience fee on top of course");
		int option = multi(false,
			"Use bank chest - 1000 gold",
			"No thanks!",
			"Take fee from bank until logout");
		if (option == 0) {
			say("Alright");
			if (ifheld(ItemId.COINS.id(), 1000)) {
				mes("You hand McGrubor the coins");
				Item itemToRemove = new Item(ItemId.COINS.id(), 1000);
				if (player.getCarriedItems().remove(itemToRemove) == -1) return;
				delay(3);
				mes("You open the bank chest");
				delay(3);
				openBank(player);
			} else {
				npcsay("Looks like you don't have enough coins with you",
					"Best start walking to the bank then");
			}
		} else if (option == 1) {
			say("No thanks!");
		}else if (option == 2) {
			say("I'm going to be here for a while",
				"You can just take the fee from my bank");
			if (takeFromBank(player)) {
				player.setAttribute("mcgrubor_bank", true);
				mes("You open the bank chest and Mr. McGrubor takes his fee");
				delay(3);
				openBank(player);
			} else {
				npcsay("What are you talking about?",
					"You don't have enough gold in your bank");
			}
		}
	}

	@Override
	public void onTalkNpc(Player player, Npc npc) {
		if (npc.getID() == NpcId.FORESTER_WOODCUTTING_GUILD.id()) {
			boolean paid = hasPass(player);
			int option = paid ? multi("Can I go in?", "What is this place?")
				: multi("Can I go in?", "What is this place?", ASK_ABOUT_FEE);
			if (option == 0) {
				if (paid) enterWithPass(player);
				else foresterDialogue(player);
			} else if (option == 1) {
				npcsay("This is McGrubor's wood",
					paid ? "Mr. McGrubor says you've already paid your way."
						: "For a small fee you can go in and cut the trees");
			} else if (option == 2) {
				npcsay(ASK_OWNER);
			}
		} else if (npc.getID() == NpcId.MCGRUBOR.id()) {
			String chest = "Can I use your bank chest?";
			String dogs = "Your guard dogs keep attacking me";
			int option = hasPass(player) ? multi(chest, dogs) : multi(chest, dogs, ASK_ABOUT_FEE);
			if (option == 0) {
				mcGruborDialogue(player);
			} else if (option == 1) {
				npcsay("They're just doing what I trained them to do",
					"A dog isn't gonna know if you paid to be in here or not",
					"If you don't like it you can leave");
			} else if (option == 2) {
				offerPass(player);
			}
		}
	}

	@Override
	public boolean blockTalkNpc(Player player, Npc npc) {
		return npc.getID() == NpcId.FORESTER_WOODCUTTING_GUILD.id()
			|| npc.getID() == NpcId.MCGRUBOR.id();
	}
}
