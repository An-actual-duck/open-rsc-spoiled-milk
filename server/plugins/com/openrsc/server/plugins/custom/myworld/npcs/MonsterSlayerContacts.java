package com.openrsc.server.plugins.custom.myworld.npcs;

import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerGuildAccess;
import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerDialoguePlan;
import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerContactService;
import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerData;
import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerBossTasks;
import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerDefinitions;
import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerHazard;
import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerRank;
import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerState;
import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerTaskSupplies;
import com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerShopService;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.net.rsc.ActionSender;
import com.openrsc.server.net.rsc.InventoryCapacityPackets;
import com.openrsc.server.plugins.triggers.OpNpcTrigger;
import com.openrsc.server.plugins.triggers.TalkNpcTrigger;

import java.util.concurrent.ThreadLocalRandom;

import static com.openrsc.server.plugins.Functions.delay;
import static com.openrsc.server.plugins.Functions.multi;
import static com.openrsc.server.plugins.Functions.npcsay;
import static com.openrsc.server.plugins.Functions.say;

/** Player-facing contact shell; all rank/task state remains in typed Slayer services. */
public final class MonsterSlayerContacts implements TalkNpcTrigger, OpNpcTrigger {
	/** Injectable boundary keeps production dialogue and deterministic route tests aligned. */
	public interface DialogueRenderer {
		boolean render(Player player, Npc npc, MonsterSlayerDialoguePlan.Step step);
		default void npc(Player player, Npc npc, String... text) { npcsay(player, npc, text); }
		default void player(Player player, Npc npc, String text) { say(player, npc, text); }
		default int choose(Player player, String... choices) { return multi(player, choices); }
		default void pause() { delay(); }
	}
	private static final int FIRST_ASSOCIATE = 852;
	private static final int FIRST_AMBIENT = 858;
	private static final int RADIMUS_GUILD = 785;
	private static final int[] CONTACT_NPC_IDS = {846, 847, 848, 849, 850, RADIMUS_GUILD};
	private static final String[] CONTACTS = {"falador", "port_sarim", "brimhaven", "champions", "heroes", "legends"};
	private static final String[] SATCHEL_COMPLETION_LINES = {
		"That should do it! I was able to add another pocket.",
		"Looks good to me. You should have a tad more room now.",
		"That's the stitching sorted. You've room for one more thing now.",
		"Much better. That should let you hold a couple extra things.",
		"You'll be able to fit at least two more weapons in there now.",
		"You'd better be grateful. I've got practically a whole extra side bag on there for you!"
	};
	private static final MonsterSlayerRank[] REQUIRED = {MonsterSlayerRank.FLEDGLING, MonsterSlayerRank.INITIATE, MonsterSlayerRank.VETERAN, MonsterSlayerRank.ELITE, MonsterSlayerRank.CHAMPION, MonsterSlayerRank.HERO};
	private static final String[] HOBART_FOLLOW_UP_REMARKS = {
		"Right then, back to it. Try not to make a spectacle of yourself.",
		"Good. I was starting to think you'd gone soft.",
		"Come back for more work anytime.",
		"There's always another mess needing a capable pair of hands.",
		"That's the spirit. Don't keep the monsters waiting."
	};
	private static final String[] MARA_ASSIGNMENT_REMARKS = {
		"Steady hands make lighter work.",
		"Take your time and do the job properly.",
		"Keep your footing. Strength is no use flat on your back.",
		"A hard day's work is still just a day. You'll manage.",
		"Pack what you need, and mind yourself out there."
	};
	private static final String[] MARA_FIRST_TASK_WELCOME = {
		"Right, you must be the newest among the Adepts.",
		"Getting here means you can swing a sword.",
		"Better than a goblin can stab a spear.",
		"Glad to have you."
	};
	private static final String[] BRAN_FIRST_TASK_WELCOME = {
		"Hah! A new Veteran!",
		"Veterans are the best of the best!",
		"Let's see if you can prove it."
	};
	private static final String[] BRAN_ASSIGNMENT_REMARKS = {
		"Now that's work worthy of a Veteran!",
		"Ha! Show them why we're the best!",
		"Make it loud enough to hear from the Blue Moon!",
		"A proper hunt! I almost envy you!",
		"Go on! Give me something worth boasting about!"
	};
	private static final String[] DORAN_ASSIGNMENT_REMARKS = {
		"Right! Keep steady, finish the job, and report back!",
		"Good! Straight to it, then straight back!",
		"Ha! A fine assignment for an Elite!",
		"No need for speeches! You know the work!",
		"Off you go! We'll celebrate when it's done!"
	};
	private static final String[] SELLA_ASSIGNMENT_REMARKS = {
		"Stand firm. Every foe defeated leaves someone safer.",
		"Fight with courage, and remember who you fight for.",
		"Let the people of this world sleep easier tonight.",
		"A hero's strength is measured by whom they protect.",
		"Go boldly. The people of this world are counting on us."
	};
	private static final String[] RADIMUS_ASSIGNMENT_REMARKS = {
		"Very well. Let us see whether your reputation is deserved.",
		"The Guild remembers deeds, not excuses.",
		"Do be proactive. Greatness rarely waits to be instructed.",
		"Another trial awaits. I trust you came prepared.",
		"History favors those who finish what they begin."
	};
	private static final String[] HOBART_MEMBERSHIP_PROOF = {
		"Right, show me your stamp then to prove your membership.", "You mean you aren't even a fledgling?!",
		"Well this won't do. Hm...", "Right, I got it!", "I can think of no fouler beast to slay for your first task.",
		"My thirst! Quickly! A drink!"
	};
	private static final String[] HOBART_DRINK_RETURN = {
		"Splendid! Now hold out your hand.", "The most official of stamps. Welcome aboard."
	};
	private final DialogueRenderer dialogue;
	public MonsterSlayerContacts() { this(new DialogueRenderer() { public boolean render(Player player, Npc npc, MonsterSlayerDialoguePlan.Step step) { if (step.getSpeaker() == MonsterSlayerDialoguePlan.Speaker.NPC) npcsay(player, npc, step.getText()); else say(player, npc, step.getText()); return true; }}); }
	public MonsterSlayerContacts(DialogueRenderer dialogue) { if (dialogue == null) throw new IllegalArgumentException("dialogue renderer is required"); this.dialogue = dialogue; }

	@Override public boolean blockTalkNpc(Player player, Npc npc) {
		// Radimus's authentic quest plugin delegates completed-quest Talk-to here
		// after preserving pending quest rewards and legacy Odyssey recovery.
		return (isContact(npc) && npc.getID() != RADIMUS_GUILD) || isAssociate(npc) || isAmbient(npc);
	}
	@Override public boolean blockOpNpc(Player player, Npc npc, String command) {
		return isContact(npc) ? "Task".equalsIgnoreCase(command)
			: isAssociate(npc) && isAssociateShopOperation(command);
	}
	@Override public void onTalkNpc(Player player, Npc npc) {
		if (isAmbient(npc)) { npcsay(player, npc, ambient(npc.getID() - FIRST_AMBIENT)); return; }
		if (isAssociate(npc)) { associate(player, npc, false); return; }
		contact(player, npc, false);
	}
	@Override public void onOpNpc(Player player, Npc npc, String command) {
		if (isAssociate(npc) && isAssociateShopOperation(command)) { associate(player, npc, true); return; }
		if (isContact(npc)) contact(player, npc, true);
	}
	private void contact(Player player, Npc npc, boolean shortcut) {
		int index = contactIndex(npc);
		if (index < 0) return;
		MonsterSlayerData data = player.getWorld().getMonsterSlayerData();
		MonsterSlayerState.Snapshot state;
		try { state = MonsterSlayerState.read(player.getCache(), data); } catch (RuntimeException ex) { player.message("Your Monster Slayer record needs staff attention."); return; }
		MonsterSlayerContactService service = new MonsterSlayerContactService(data, player.getWorld().getMonsterSlayerTaskService());
		if (index == 0 && state.getRank() == MonsterSlayerRank.UNSTAMPED) { introduction(player, npc, service, state, shortcut); return; }
		if (state.getRank().isAtLeast(data.getContact(CONTACTS[index]).getAwardedRank())
			&& state.getMandatoryCursors().get(CONTACTS[index]).intValue() == data.getContact(CONTACTS[index]).getMandatoryTasks().size()
			&& !state.isPromotionAcknowledged(CONTACTS[index], data)) {
			if (!hostGuildAllows(player, index)) { dialogue.npc(player, npc, "You need to meet this guild's normal entry requirements first."); return; }
			if (!renderPromotion(player, npc, index)) return;
			if (!service.acknowledgePromotion(player, CONTACTS[index]).isAccepted()) player.message("Your Monster Slayer promotion could not be recorded.");
			return;
		}
		if (shortcut && !state.getRank().isAtLeast(REQUIRED[index])) { dialogue.npc(player, npc, contactRefusal(index, state.getRank())); return; }
		if (shortcut && !hostGuildAllows(player, index)) { dialogue.npc(player, npc, "You need to meet this guild's normal entry requirements first."); return; }
		if (!shortcut) {
			dialogue.npc(player, npc, contactGreeting(index));
			int choice = speakChoice(player, npc, contactChoices(index));
			if (index == 0 && choice == 1) {
				dialogue.npc(player, npc, hobartRankAdvice(state.getRank()));
				return;
			}
			if (choice != 0) return;
			dialogue.npc(player, npc, contactProof(index));
			if (!state.getRank().isAtLeast(REQUIRED[index])) { dialogue.player(player, npc, missingProofResponse(index)); dialogue.npc(player, npc, contactRefusal(index, state.getRank())); return; }
			if (!hostGuildAllows(player, index)) { dialogue.npc(player, npc, "You need to meet this guild's normal entry requirements first."); return; }
			dialogue.player(player, npc, "Right here!");
			if (shouldUseMaraFirstTaskWelcome(index, state)) dialogue.npc(player, npc, maraFirstTaskWelcome());
			if (shouldUseBranFirstTaskWelcome(index, state)) dialogue.npc(player, npc, branFirstTaskWelcome());
			if (shouldUseDoranFirstTaskWelcome(index, state)
				&& !renderDialoguePlan(player, npc, MonsterSlayerDialoguePlan.doranFirstTaskWelcome())) return;
			if (shouldUseSellaFirstTaskWelcome(index, state)
				&& !renderDialoguePlan(player, npc, MonsterSlayerDialoguePlan.sellaFirstTaskWelcome())) return;
			if (shouldUseRadimusFirstTaskWelcome(index, state)
				&& !renderDialoguePlan(player, npc, MonsterSlayerDialoguePlan.radimusFirstTaskWelcome())) return;
		}
		MonsterSlayerContactService.Result result = service.requestTask(player, CONTACTS[index]);
		if (!result.isAccepted()) {
			if (result.getReason().equals("active-task")) {
				MonsterSlayerDefinitions.Task active = data.getTask(state.getActiveTaskKey());
				String[] warnings = hazardWarningLines(active);
				if (warnings.length > 0) dialogue.npc(player, npc, warnings);
				dialogue.npc(player, npc, "Your current task is " + state.getActiveKills() + " of " + active.getRequiredKills() + " " + active.getDisplayName(data.getFamily(active.getFamilyKey()).getDisplayName()) + ".");
			} else dialogue.npc(player, npc, taskAssignmentFailureLine(result.getReason()));
			return;
		}
		if (index == 0 && state.getRank() == MonsterSlayerRank.FLEDGLING
			&& state.getMandatoryCursors().get("falador").intValue() == 0)
			dialogue.npc(player, npc, hobartFirstTaskWelcome());
		if (shouldUseHobartFollowUpRemark(index, state.getTasksCompleted())) dialogue.npc(player, npc, hobartFollowUpRemark());
		if (shouldUseMaraAssignmentRemark(index, state)) dialogue.npc(player, npc, maraAssignmentRemark());
		String taskKey = MonsterSlayerState.read(player.getCache(), data).getActiveTaskKey();
		MonsterSlayerDefinitions.Task task = data.getTask(taskKey);
		if (shouldUseBranAssignmentRemark(index, state)) dialogue.npc(player, npc, branAssignmentRemark(task));
		if (shouldUseDoranAssignmentRemark(index, state)) dialogue.npc(player, npc, doranAssignmentRemark(task));
		if (!shortcut && shouldUseSellaAssignmentRemark(index, state)) dialogue.npc(player, npc, sellaAssignmentRemark());
		if (!shortcut && shouldUseRadimusAssignmentRemark(index, state)) dialogue.npc(player, npc, radimusAssignmentRemark());
		String[] warnings = hazardWarningLines(task);
		if (warnings.length > 0) dialogue.npc(player, npc, warnings);
		dialogue.npc(player, npc, "Your next task is to slay " + task.getRequiredKills() + " " + task.getDisplayName(data.getFamily(task.getFamilyKey()).getDisplayName()) + ".");
		String[] supplies = taskSupplyLines(player, result.getTaskResult().getGrantedStarterItems());
		if (supplies.length > 0) dialogue.npc(player, npc, supplies);
	}
	/** Assignment-only acknowledgement; reminders never promise or grant more supplies. */
	public static String[] taskSupplyLines(Player player, MonsterSlayerDefinitions.Task task) {
		return taskSupplyLines(player, MonsterSlayerTaskSupplies.itemIds(task));
	}
	public static String[] taskSupplyLines(Player player, java.util.List<Integer> ids) {
		if (ids.isEmpty()) return new String[0];
		java.util.List<String> names = new java.util.ArrayList<String>();
		for (int id : ids) names.add(player.getWorld().getServer().getEntityHandler().getItemDef(id).getName());
		return new String[] {"Take these starter supplies: " + String.join(", ", names) + ".",
			"Each one has three uses. A Slayer associate can sell you more."};
	}
	public static String taskAssignmentFailureLine(String reason) {
		if ("inventory_full".equals(reason)) return "Make room in your inventory for the task supplies, then ask me again.";
		if ("supplies_unavailable".equals(reason)) return "I can't safely give you the supplies for that task right now. No task was assigned.";
		if ("supplies_failed".equals(reason)) return "I couldn't prepare your task supplies. No task was assigned. Please try again.";
		return "Not yet. Your record is not ready for another task.";
	}
	private void introduction(Player player, Npc npc, MonsterSlayerContactService service, MonsterSlayerState.Snapshot state, boolean shortcut) {
		if (shortcut) { npcsay(player, npc, "No stamp, no task. Fetch a Rising Sun ale first."); return; }
		if (state.getIntroStage() == 0) {
			npcsay(player, npc, "'Ello there! Looking for Monster Slayer work?");
			if (speakChoice(player, npc, "You bet I want to slay some monsters.", "Not today, thanks.") != 0) return;
			npcsay(player, npc, HOBART_MEMBERSHIP_PROOF[0]);
			say(player, npc, "Stamp?");
			npcsay(player, npc, HOBART_MEMBERSHIP_PROOF[1], HOBART_MEMBERSHIP_PROOF[2], HOBART_MEMBERSHIP_PROOF[3], HOBART_MEMBERSHIP_PROOF[4], HOBART_MEMBERSHIP_PROOF[5]);
			say(player, npc, "You can count on me!");
			service.beginIntroduction(player); return;
		}
		int[] offeredAles = MonsterSlayerContactService.eligibleRisingSunAleIds(player);
		if (offeredAles.length == 0) { npcsay(player, npc, "Still dry?", "Bring me a drink from the barmaid."); return; }
		npcsay(player, npc, "Ah, refreshments!", "A proper guild matter at last.");
		String[] choices = new String[offeredAles.length + 1];
		for (int choice = 0; choice < offeredAles.length; choice++) choices[choice] = MonsterSlayerContactService.risingSunAleOfferLabel(offeredAles[choice]);
		choices[choices.length - 1] = "Not yet";
		int selected = speakChoice(player, npc, choices);
		int selectedAleId = MonsterSlayerContactService.selectedRisingSunAleId(offeredAles, selected);
		if (selectedAleId == -1) return;
		MonsterSlayerContactService.Result result = service.completeIntroductionWithRisingSunAle(player, selectedAleId);
		if (!result.isAccepted()) { player.message(aleFailureMessage(result.getReason())); return; }
		npcsay(player, npc, HOBART_DRINK_RETURN[0]);
		say(player, npc, "Oh, you weren't kidding. This is like... a stamp.");
		npcsay(player, npc, HOBART_DRINK_RETURN[1]);
		npcsay(player, npc, "You're a Fledgling Monster Slayer now.", "Return when you're ready for work.");
	}
	/** Keeps transaction outcomes truthful without exposing persistence details to players. */
	public static String aleFailureMessage(String reason) {
		if ("missing-rising-sun-ale".equals(reason)) return "You haven't got a Rising Sun ale yet. Visit the barmaid and come back.";
		if ("state-write-failed".equals(reason)) return "Your Rising Sun ale was returned, but your Monster Slayer rank could not be recorded. Please try again.";
		if ("refund-failed".equals(reason)) return "Your rank record failed and your Rising Sun ale could not be returned. Please contact staff.";
		return "Your Monster Slayer record needs staff attention.";
	}
	private void associate(Player player, Npc npc, boolean trade) {
		int index = npc.getID() - FIRST_ASSOCIATE;
		try {
			if (trade) { MonsterSlayerChallengeShops.open(player, npc, CONTACTS[index]); return; }
			dialogue.npc(player, npc, associateGreetingLines(index));
			int choice = index == 5
				? speakChoice(player, npc, "What kind of supplies do you sell?", "Can you upgrade my satchel?", "No thanks.", "Boss tasks")
				: speakChoice(player, npc, "What kind of supplies do you sell?", "Can you upgrade my satchel?", "No thanks.");
			if (choice == 0) { dialogue.npc(player, npc, associateSupplyLines(index)); return; }
			if (choice == 1) purchaseSatchelUpgrade(player, npc, index);
			if (choice == 3 && index == 5) {
				MonsterSlayerData data = player.getWorld().getMonsterSlayerData();
				java.util.List<MonsterSlayerBossTasks.Boss> available = new java.util.ArrayList<>();
				java.util.List<String> labels = new java.util.ArrayList<>();
				for (MonsterSlayerBossTasks.Boss candidate : MonsterSlayerBossTasks.Boss.values()) {
					if (data.getTask(candidate.taskKey()) == null) continue;
					available.add(candidate);
					labels.add(candidate.displayName);
				}
				labels.add("Never mind.");
				int selected = speakChoice(player, npc, labels.toArray(new String[0]));
				if (selected < 0 || selected >= available.size()) return;
				MonsterSlayerBossTasks.Boss boss = available.get(selected);
				boolean enable = !boss.optedIn(player);
				int confirm = speakChoice(player, npc, enable ? "I'm ready for " + boss.displayName + " tasks" : "I'm unable to complete", "Never mind.");
				if (confirm == 0) dialogue.npc(player, npc,
					MonsterSlayerBossTasks.choose(player, data, boss, enable));
			}
		} catch (RuntimeException ex) { player.message("Your Monster Slayer record needs staff attention."); }
	}

	/** One permanent, ordered entitlement per associate. This does not need a
	 * free inventory slot because the server expands admission capacity itself. */
	private void purchaseSatchelUpgrade(Player player, Npc npc, int index) {
		if (!InventoryCapacityPackets.isSupported(player)) {
			dialogue.npc(player, npc, "Your client must be updated before I can expand this satchel safely.");
			return;
		}
		MonsterSlayerData data = player.getWorld().getMonsterSlayerData();
		if (data == null) { player.message("Your Monster Slayer record needs staff attention."); return; }
		// Capacity purchases have no shared stock. A local service keeps this
		// transaction independent of the installed map runtime's World snapshot.
		MonsterSlayerShopService service = new MonsterSlayerShopService(data);
		com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerDefinitions.Shop shop = data.getShop(CONTACTS[index]);
		MonsterSlayerState.Snapshot state = MonsterSlayerState.read(player.getCache(), data);
		MonsterSlayerState.InventoryUpgrade upgrade = MonsterSlayerState.InventoryUpgrade.valueOf(shop.getKey().toUpperCase());
		if ((state.getInventoryUpgrades() & upgrade.getBit()) != 0) {
			dialogue.npc(player, npc, "Looks like I already did this upgrade.");
			return;
		}
		if (state.getInventoryUpgrades() != precedingUpgradeMask(upgrade)) {
			dialogue.npc(player, npc, missingPriorSatchelUpgradesLine());
			return;
		}
		long price = shop.getCapacityUpgrade().getCost().get(shop.getChallenge());
		dialogue.npc(player, npc, satchelUpgradeCostLine(price, shop.getChallenge()),
			"I can only do one upgrade per satchel as well.");
		if (speakChoice(player, npc, "Totally worth it.", "No thanks.") != 0) return;
		MonsterSlayerShopService.Result result = service.purchaseCapacity(player, shop.getKey());
		if (result.isSuccessful()) {
			InventoryCapacityPackets.send(player);
			ActionSender.sendInventory(player); // sends capacity before refreshed inventory contents
			dialogue.npc(player, npc, "Okay, hold on while I stitch this.");
			dialogue.pause();
			dialogue.npc(player, npc, SATCHEL_COMPLETION_LINES[index]);
		}
		else if ("locked-or-points".equals(result.getReason())) {
			MonsterSlayerState.Snapshot latest = MonsterSlayerState.read(player.getCache(), data);
			if ((latest.getInventoryUpgrades() & upgrade.getBit()) != 0) dialogue.npc(player, npc, "Looks like I already did this upgrade.");
			else if (latest.getBalances().get(shop.getChallenge()) < price) dialogue.npc(player, npc, insufficientSatchelCoinsLine());
			else dialogue.npc(player, npc, missingPriorSatchelUpgradesLine());
		}
		else dialogue.npc(player, npc, "That satchel upgrade could not be completed. Nothing was spent.");
	}
	private static int precedingUpgradeMask(MonsterSlayerState.InventoryUpgrade target) {
		int mask = 0;
		for (MonsterSlayerState.InventoryUpgrade upgrade : MonsterSlayerState.InventoryUpgrade.values()) {
			if (upgrade == target) return mask;
			mask |= upgrade.getBit();
		}
		throw new IllegalArgumentException("Unknown satchel upgrade");
	}
	/** Exact dialogue text is derived from the typed server cost. */
	public static String satchelUpgradeCostLine(long price,
			com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerChallenge challenge) {
		if (price <= 0L || challenge == null) {
			throw new IllegalArgumentException("Invalid satchel-upgrade quote");
		}
		return "I can, but it'll cost you " + price + " "
			+ challenge.getDisplayName().toLowerCase() + " coins.";
	}
	/** Echoes a menu selection through normal player speech before its branch acts. */
	private int speakChoice(Player player, Npc npc, String... choices) {
		int selected = dialogue.choose(player, choices);
		String response = selectedChoice(selected, choices);
		if (response != null) dialogue.player(player, npc, response);
		return selected;
	}
	/** Read-only seam: menu choices must be rendered as player speech before a branch advances. */
	public static String selectedChoice(int selected, String... choices) {
		return selected >= 0 && selected < choices.length ? choices[selected] : null;
	}
	private static boolean isContact(Npc npc) { return contactIndex(npc) >= 0; }
	private static int contactIndex(Npc npc) {
		if (npc == null) return -1;
		for (int index = 0; index < CONTACT_NPC_IDS.length; index++)
			if (CONTACT_NPC_IDS[index] == npc.getID()) return index;
		return -1;
	}
	private static boolean isAssociate(Npc npc) { return npc.getID() >= FIRST_ASSOCIATE && npc.getID() < FIRST_AMBIENT; }
	private static boolean isAmbient(Npc npc) { return npc.getID() >= FIRST_AMBIENT && npc.getID() < FIRST_AMBIENT + 3; }
	private static String hobartFollowUpRemark() { return hobartFollowUpRemark(ThreadLocalRandom.current().nextInt(HOBART_FOLLOW_UP_REMARKS.length)); }
	/** Test seam for bounded, task-independent Hobart flavour dialogue. */
	public static String hobartFollowUpRemark(int index) {
		if (index < 0 || index >= HOBART_FOLLOW_UP_REMARKS.length) throw new IllegalArgumentException("Hobart dialogue index is out of range");
		return HOBART_FOLLOW_UP_REMARKS[index];
	}
	public static boolean shouldUseHobartFollowUpRemark(int contactIndex, long tasksCompleted) {
		return contactIndex == 0 && tasksCompleted > 0L;
	}
	/** Authoritative cursor zero plus no assignment identifies Mara's one-time first-task welcome. */
	public static boolean shouldUseMaraFirstTaskWelcome(int contactIndex, MonsterSlayerState.Snapshot state) {
		return contactIndex == 1 && state != null && state.getRank() == MonsterSlayerRank.INITIATE
			&& state.getActiveTaskKey() == null && state.getMandatoryCursors().get(CONTACTS[1]).intValue() == 0;
	}
	/** Later mandatory and repeatable assignments receive Mara-specific bounded flavour. */
	public static boolean shouldUseMaraAssignmentRemark(int contactIndex, MonsterSlayerState.Snapshot state) {
		return contactIndex == 1 && state != null && state.getActiveTaskKey() == null
			&& state.getMandatoryCursors().get(CONTACTS[1]).intValue() > 0;
	}
	private static String maraAssignmentRemark() { return maraAssignmentRemark(ThreadLocalRandom.current().nextInt(MARA_ASSIGNMENT_REMARKS.length)); }
	/** Test seam for Mara's bounded, assignment-only flavour. */
	public static String maraAssignmentRemark(int index) {
		if (index < 0 || index >= MARA_ASSIGNMENT_REMARKS.length) throw new IllegalArgumentException("Mara dialogue index is out of range");
		return MARA_ASSIGNMENT_REMARKS[index];
	}
	/** Defensive copy of Mara's first Port Sarim assignment welcome. */
	public static String[] maraFirstTaskWelcome() { return MARA_FIRST_TASK_WELCOME.clone(); }
	/** Authoritative Veteran cursor zero identifies Bran's one-time first-task welcome. */
	public static boolean shouldUseBranFirstTaskWelcome(int contactIndex, MonsterSlayerState.Snapshot state) {
		return contactIndex == 2 && state != null && state.getRank() == MonsterSlayerRank.VETERAN
			&& state.getActiveTaskKey() == null && state.getMandatoryCursors().get(CONTACTS[2]).intValue() == 0;
	}
	/** Defensive copy of Bran's first Blue Moon assignment welcome. */
	public static String[] branFirstTaskWelcome() { return BRAN_FIRST_TASK_WELCOME.clone(); }
	/** First-task ceremony remains unchanged; later mandatory and repeatable work receives Bran's flavour. */
	public static boolean shouldUseBranAssignmentRemark(int contactIndex, MonsterSlayerState.Snapshot state) {
		return contactIndex == 2 && state != null && !shouldUseBranFirstTaskWelcome(contactIndex, state);
	}
	private static String branAssignmentRemark(MonsterSlayerDefinitions.Task task) {
		if (task == null) throw new IllegalArgumentException("Bran task is required");
		if (task.getHazards().isEmpty()) {
			return branAssignmentRemark(task, ThreadLocalRandom.current().nextInt(BRAN_ASSIGNMENT_REMARKS.length));
		}
		int hazardIndex = ThreadLocalRandom.current().nextInt(task.getHazards().size());
		String[] remarks = branHazardRemarks(task.getHazards().get(hazardIndex));
		return remarks[ThreadLocalRandom.current().nextInt(remarks.length)];
	}
	/**
	 * Deterministic test/review seam. Advice is selected only from hazards on the
	 * authoritative task definition; hazard-free work receives personality only.
	 */
	public static String branAssignmentRemark(MonsterSlayerDefinitions.Task task, int selection) {
		if (task == null) throw new IllegalArgumentException("Bran task is required");
		if (selection < 0) throw new IllegalArgumentException("Bran dialogue selection is out of range");
		if (task.getHazards().isEmpty()) return BRAN_ASSIGNMENT_REMARKS[selection % BRAN_ASSIGNMENT_REMARKS.length];
		int hazardIndex = selection % task.getHazards().size();
		String[] remarks = branHazardRemarks(task.getHazards().get(hazardIndex));
		return remarks[(selection / task.getHazards().size()) % remarks.length];
	}
	private static String[] branHazardRemarks(MonsterSlayerHazard hazard) {
		if (hazard == null) throw new IllegalArgumentException("Monster Slayer hazard is required");
		if (hazard.getPreparationLines().length > 0) return hazard.getPreparationLines();
		switch (hazard) {
		case DESERT_HEAT: return new String[] {
			"Hot work! Prepare for the desert heat!",
			"The desert heat is part of the fight! Prepare for it!"
		};
		case WILDERNESS: return new String[] {
			"The Wilderness has plenty of them! Mind the risk!",
			"Try the Wilderness if you dare! Go prepared!"
		};
		case PRAYER_DRAIN: return new String[] {
			"They drain Worship! Plan your supplies around it!",
			"Expect Worship drain! Don't rely on full Worship points!"
		};
		case POISON: return new String[] {
			"Poison on this one! Bring an antidote and keep swinging!",
			"Pack an antidote! Be ready before the poison sets in!"
		};
		case DRAGON_FIRE: return new String[] {
			"Dragon fire! Take the right protection!",
			"Expect dragon fire! Prepare before you face it!"
		};
		default: throw new IllegalArgumentException("Unsupported Monster Slayer hazard");
		}
	}
	/** Authoritative Elite cursor zero identifies Doran's one-time typed welcome. */
	public static boolean shouldUseDoranFirstTaskWelcome(int contactIndex, MonsterSlayerState.Snapshot state) {
		return contactIndex == 3 && state != null && state.getRank() == MonsterSlayerRank.ELITE
			&& state.getActiveTaskKey() == null && state.getMandatoryCursors().get(CONTACTS[3]).intValue() == 0;
	}
	/** Later mandatory and repeatable Champions assignments receive Doran's bounded flavour. */
	public static boolean shouldUseDoranAssignmentRemark(int contactIndex, MonsterSlayerState.Snapshot state) {
		return contactIndex == 3 && state != null && !shouldUseDoranFirstTaskWelcome(contactIndex, state);
	}
	private static String doranAssignmentRemark(MonsterSlayerDefinitions.Task task) {
		if (task == null) throw new IllegalArgumentException("Doran task is required");
		if (task.getHazards().isEmpty()) {
			return doranAssignmentRemark(task, ThreadLocalRandom.current().nextInt(DORAN_ASSIGNMENT_REMARKS.length));
		}
		int hazardIndex = ThreadLocalRandom.current().nextInt(task.getHazards().size());
		String[] remarks = doranHazardRemarks(task.getHazards().get(hazardIndex));
		return remarks[ThreadLocalRandom.current().nextInt(remarks.length)];
	}
	/** Deterministic seam proving that Doran's mechanical advice comes only from task hazards. */
	public static String doranAssignmentRemark(MonsterSlayerDefinitions.Task task, int selection) {
		if (task == null) throw new IllegalArgumentException("Doran task is required");
		if (selection < 0) throw new IllegalArgumentException("Doran dialogue selection is out of range");
		if (task.getHazards().isEmpty()) return DORAN_ASSIGNMENT_REMARKS[selection % DORAN_ASSIGNMENT_REMARKS.length];
		int hazardIndex = selection % task.getHazards().size();
		String[] remarks = doranHazardRemarks(task.getHazards().get(hazardIndex));
		return remarks[(selection / task.getHazards().size()) % remarks.length];
	}
	/** Authoritative Champion cursor zero identifies Sella's one-time welcome. */
	public static boolean shouldUseSellaFirstTaskWelcome(int contactIndex, MonsterSlayerState.Snapshot state) {
		return contactIndex == 4 && state != null && state.getRank() == MonsterSlayerRank.CHAMPION
			&& state.getActiveTaskKey() == null && state.getMandatoryCursors().get(CONTACTS[4]).intValue() == 0;
	}
	/** Later mandatory and repeatable Heroes assignments receive Sella's bounded flavour. */
	public static boolean shouldUseSellaAssignmentRemark(int contactIndex, MonsterSlayerState.Snapshot state) {
		return contactIndex == 4 && state != null && !shouldUseSellaFirstTaskWelcome(contactIndex, state);
	}
	private static String sellaAssignmentRemark() {
		return sellaAssignmentRemark(ThreadLocalRandom.current().nextInt(SELLA_ASSIGNMENT_REMARKS.length));
	}
	/** Deterministic test/review seam for Sella's altruistic assignment voice. */
	public static String sellaAssignmentRemark(int index) {
		if (index < 0 || index >= SELLA_ASSIGNMENT_REMARKS.length)
			throw new IllegalArgumentException("Sella dialogue index is out of range");
		return SELLA_ASSIGNMENT_REMARKS[index];
	}
	/** Authoritative Hero cursor zero identifies Radimus's one-time welcome. */
	public static boolean shouldUseRadimusFirstTaskWelcome(int contactIndex, MonsterSlayerState.Snapshot state) {
		return contactIndex == 5 && state != null && state.getRank() == MonsterSlayerRank.HERO
			&& state.getActiveTaskKey() == null && state.getMandatoryCursors().get(CONTACTS[5]).intValue() == 0;
	}
	/** Later mandatory and repeatable Legends assignments receive Radimus's bounded flavour. */
	public static boolean shouldUseRadimusAssignmentRemark(int contactIndex, MonsterSlayerState.Snapshot state) {
		return contactIndex == 5 && state != null && !shouldUseRadimusFirstTaskWelcome(contactIndex, state);
	}
	private static String radimusAssignmentRemark() {
		return radimusAssignmentRemark(ThreadLocalRandom.current().nextInt(RADIMUS_ASSIGNMENT_REMARKS.length));
	}
	/** Deterministic test/review seam for Radimus's established guildmaster voice. */
	public static String radimusAssignmentRemark(int index) {
		if (index < 0 || index >= RADIMUS_ASSIGNMENT_REMARKS.length)
			throw new IllegalArgumentException("Radimus dialogue index is out of range");
		return RADIMUS_ASSIGNMENT_REMARKS[index];
	}
	private static String[] doranHazardRemarks(MonsterSlayerHazard hazard) {
		if (hazard == null) throw new IllegalArgumentException("Monster Slayer hazard is required");
		if (hazard.getPreparationLines().length > 0) return hazard.getPreparationLines();
		switch (hazard) {
		case DESERT_HEAT: return new String[] {
			"Desert heat! Prepare for it, then get moving!",
			"Hot work ahead! Pack for the desert heat!"
		};
		case WILDERNESS: return new String[] {
			"Plenty of them in the Wilderness! Stay sharp if you go!",
			"Try the Wilderness if you like! Keep your wits about you!"
		};
		case PRAYER_DRAIN: return new String[] {
			"Worship drain! Plan your supplies around it!",
			"Expect Worship drain! Prepare, then press on!"
		};
		case POISON: return new String[] {
			"Poison! Bring an antidote and you'll manage!",
			"Pack an antidote! No sense losing to poison!"
		};
		case DRAGON_FIRE: return new String[] {
			"Dragon fire! Take the right protection!",
			"Expect dragon fire! Prepare before you charge in!"
		};
		default: throw new IllegalArgumentException("Unsupported Monster Slayer hazard");
		}
	}
	/** Exact short lines for the pre-membership flow; callers receive a defensive copy. */
	public static String[] hobartMembershipProofLines() { return HOBART_MEMBERSHIP_PROOF.clone(); }
	/** Exact short lines spoken after a selected eligible drink is accepted. */
	public static String[] hobartDrinkReturnLines() { return HOBART_DRINK_RETURN.clone(); }
	/** Shown only after the first real assignment succeeds, including the Task shortcut. */
	public static String[] hobartFirstTaskWelcome() {
		return new String[] {"Right then. Time for some proper work.",
			"Once you've done enough tasks for me,",
			"I'll award you the rank of Adept.",
			"Just keep at it. You'll get there.",
			"The monsters certainly aren't going anywhere."};
	}
	/** Read-only advice follows the player's current standing rather than assigning work. */
	public static String[] hobartRankAdvice(MonsterSlayerRank rank) {
		if (rank == MonsterSlayerRank.LEGEND) return new String[] {
			"You're a Legend already!",
			"No higher rank for me to hand you.",
			"Radimus can still keep you busy, mind."};
		if (rank.isAtLeast(MonsterSlayerRank.INITIATE)) {
			String[] destination = rankDestination(rank).split(" at ", 2);
			return new String[] {"You've outgrown my work for promotions.",
				"Go and see " + destination[0] + ".", "At " + destination[1] + ".",
				"Keep doing their tasks. Put in the work."};
		}
		return new String[] {"Just keep doing the tasks I give you.",
			"It's all about putting in the work.",
			"Once you've done enough, I'll make you an Adept.",
			"Can't hand out promotions for drinking, can I?"};
	}
	/** Contact-specific greeting seam; every later contact follows the same proof-first pattern. */
	public static String contactGreeting(int index) { String[] lines = {"Oh, it's you again. Another task then?", "Are you here to slay monsters?", "Back for another hard job? The Blue Moon has seen worse.", "Ah! An Elite hunter. Here for a real challenge?", "Do you stand ready to defend this world?", "Have you come seeking a task worthy of a legend?"}; return lines[index]; }
	/** Natural yes/no responses; menu text is repeated as player speech before continuing. */
	public static String[] contactChoices(int index) { String[][] choices = {{"Yes please.", "How do I earn my next rank?", "Not now."}, {"Yes, I am.", "No, not today."}, {"Yes please.", "Not now."}, {"Yes please.", "Not now."}, {"Yes please.", "Not now."}, {"I have.", "Not today."}}; return choices[index].clone(); }
	/** The rank proof required before normal assignment is attempted. */
	public static String contactProof(int index) { String[] lines = {"Stamp?", "Let's see that Adept sticker.", "Button?", "Badge, if you please!", "Your medal.", "Then let me see your Hero's crest."}; return lines[index]; }
	/** Player acknowledgement after a proof request but before a proof-gated refusal. */
	public static String missingProofResponse(int index) { String[] lines = {"Oh, I don't have one.", "Oh, I don't have one.", "Oh, I don't have one.", "Oh, I don't have one.", "Oh, I don't have one.", "Oh, I don't have one."}; return lines[index]; }
	/**
	 * Rank-aware refusal: the contacted NPC keeps their own voice while the
	 * destination follows the player's authoritative current progression.
	 */
	public static String contactRefusal(int contactIndex, MonsterSlayerRank playerRank) {
		if (contactIndex < 0 || contactIndex >= CONTACTS.length || playerRank == null)
			throw new IllegalArgumentException("Invalid Monster Slayer refusal context");
		String destination = rankDestination(playerRank);
		String[] lines = {
			"Not quite ready for my work yet. Go see " + destination + " first.",
			"You're not ready for my work yet. Find " + destination + " first.",
			"Not ready for Veteran work! Find " + destination + " first!",
			"Not yet! Report to " + destination + " first!",
			"Your path continues elsewhere. Seek " + destination + " before returning.",
			"Your standing is insufficient. Continue under " + destination + "."
		};
		return lines[contactIndex];
	}
	/** Current rank identifies the contact whose mandatory work advances the player. */
	public static String rankDestination(MonsterSlayerRank rank) {
		if (rank == null) throw new IllegalArgumentException("Monster Slayer rank is required");
		switch (rank) {
		case UNSTAMPED:
		case FLEDGLING: return "Hobart at the Rising Sun in Falador";
		case INITIATE: return "Mara at the Rusty Anchor in Port Sarim";
		case VETERAN: return "Bran at the Blue Moon Inn in Varrock";
		case ELITE: return "Doran at the Champions Guild";
		case CHAMPION: return "Sella at the Heroes Guild";
		case HERO:
		case LEGEND: return "Sir Radimus at the Legends Guild";
		default: throw new IllegalArgumentException("Unsupported Monster Slayer rank");
		}
	}
	private boolean renderPromotion(Player player, Npc npc, int index) {
		return renderDialoguePlan(player, npc, MonsterSlayerDialoguePlan.promotion(index));
	}
	private boolean renderDialoguePlan(Player player, Npc npc, java.util.List<MonsterSlayerDialoguePlan.Step> plan) {
		try { for (MonsterSlayerDialoguePlan.Step step : plan) if (!dialogue.render(player, npc, step)) return false; return true; }
		catch (RuntimeException failure) { return false; }
	}
	/** Read-only dialogue seam: Talk-to must not enter the shop state machine. */
	public static String[] associateGreetingLines(int index) {
		String[][] lines = {
			{"I can show you every Slayer shop.", "Or perhaps you'd like an upgrade to your satchel?"},
			{"Every Slayer shop is available here.", "I also handle this sect's satchel upgrade."},
			{"Pack for the job, not the story afterward.", "I can open any Slayer shop for you."},
			{"Doran is a nice guy, but you can never get a word in edgewise.", "I can show you every Slayer shop."},
			{"Sella sure knows how to inspire a person.", "I can show you every Slayer shop."},
			{"Sir Radimus expects much from those he calls legends.", "Fortunately, every Slayer shop is available here."}
		};
		return lines[index].clone();
	}
	public static String missingPriorSatchelUpgradesLine() {
		return "Sorry, you don't have the required prior upgrades to get this one.";
	}
	public static String insufficientSatchelCoinsLine() {
		return "You don't have enough Slayer coins to afford it.";
	}
	/** Compatibility seam retained for callers that only need the opening line. */
	public static String associateGreeting(int index) { return associateGreetingLines(index)[0]; }
	public static String[] associateSupplyLines(int index) {
		String[][] lines = {
			{"Use Trade when you are ready.", "Spend carefully. Your Fledgling points are hard won."},
			{"Use Trade when you are ready.", "Salt water ruins gear, not good preparation."},
			{"Use Trade when you are ready.", "Pack for the job, not the story afterward."},
			{"Use Trade when you are ready.", "A Champion brings the right kit."},
			{"Use Trade when you are ready.", "A Hero knows that preparation saves lives."},
			{"Use Trade when you are ready.", "That is all."}
		};
		return lines[index].clone();
	}
	/** Compatibility seam retained for callers that only need the opening supply line. */
	public static String associateSupplyLine(int index) { return associateSupplyLines(index)[0]; }
	public static boolean isAssociateShopOperation(String command) { return "Trade".equalsIgnoreCase(command) || "Shop".equalsIgnoreCase(command); }
	/** Short preparation lines in definition order, including strategy-only advice. */
	public static String[] hazardWarningLines(com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerDefinitions.Task task) {
		if (task == null || task.getHazards().isEmpty()) return new String[0];
		java.util.List<String> lines = new java.util.ArrayList<String>();
		for (MonsterSlayerHazard hazard : task.getHazards()) {
			String[] preparation = hazard.getPreparationLines();
			if (preparation.length == 0) lines.add(hazardWarningLine(hazard));
			else java.util.Collections.addAll(lines, preparation);
		}
		return lines.toArray(new String[0]);
	}
	/** Player-facing wording; enum names remain stable definition compatibility keys. */
	public static String hazardWarningLine(com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerHazard hazard) {
		if (hazard == null) throw new IllegalArgumentException("Monster Slayer hazard is required");
		if (hazard.getPreparationLines().length > 0) return hazard.getPreparationLines()[0];
		switch (hazard) {
		case PRAYER_DRAIN: return "You should expect Worship drain.";
		case DESERT_HEAT: return "You should prepare for the desert heat.";
		case WILDERNESS: return "If you're willing to risk it, the best place to find them is in the Wilderness.";
		case POISON: return "You should bring an antidote for poison.";
		case DRAGON_FIRE: return "You should prepare for dragon fire.";
		default: throw new IllegalArgumentException("Unsupported Monster Slayer hazard");
		}
	}
	private static String ambient(int index) { String[] lines = {"Fresh stamp, fresh start. I could take on a goblin with one hand!", "I keep my supplies packed and my journal dry. Sea air ruins both.", "The Blue Moon is quiet. The work outside it is not."}; return lines[index]; }
	private static boolean hostGuildAllows(Player player, int index) { return MonsterSlayerGuildAccess.allows(player, index); }
}
