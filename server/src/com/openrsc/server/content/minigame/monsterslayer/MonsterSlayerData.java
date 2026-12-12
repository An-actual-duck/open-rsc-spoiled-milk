package com.openrsc.server.content.minigame.monsterslayer;

import com.openrsc.server.constants.ItemId;
import com.openrsc.server.content.monsterslayer.GiantFrogCombat;
import com.openrsc.server.content.monsterslayer.CockatriceCombat;
import com.openrsc.server.content.monsterslayer.BansheeCombat;
import com.openrsc.server.content.monsterslayer.TerrorDogCombat;
import com.openrsc.server.content.monsterslayer.DarkBeastCombat;
import com.openrsc.server.external.ItemDefinition;
import com.openrsc.server.external.NPCDef;
import com.openrsc.server.constants.custom.MyWorldItemId;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.world.World;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerDefinitions.Category;
import static com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerDefinitions.Contact;
import static com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerDefinitions.Family;
import static com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerDefinitions.Reward;
import static com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerDefinitions.Shop;
import static com.openrsc.server.content.minigame.monsterslayer.MonsterSlayerDefinitions.Task;

/** Loads and validates the independently authored Monster Slayer definitions. */
public final class MonsterSlayerData {
	public static final int SCHEMA_VERSION = 1;
	public static final int MAX_TASK_KILLS = 10_000;
	public static final long MAX_TASK_POINTS = 10_000L;
	public static final int MAX_TASK_WEIGHT = 1_000;
	public static final int MAX_REWARD_AMOUNT = 10_000;

	private static final Logger LOGGER = LogManager.getLogger();
	private static final Pattern STABLE_KEY =
		Pattern.compile("[a-z][a-z0-9_]*(?:\\.[a-z0-9_]+)*");

	private final Map<String, Family> families;
	private final Map<String, Contact> contacts;
	private final Map<String, Task> tasks;
	private final Map<String, Shop> shops;
	private final MonsterSlayerData legacyRoster;
	private final int rosterVersion;

	public int getRosterVersion() { return rosterVersion; }
	MonsterSlayerData getLegacyRoster() { return legacyRoster; }
	MonsterSlayerData historicalRoster(int version) {
		for (MonsterSlayerData roster = this; roster != null; roster = roster.legacyRoster)
			if (roster.rosterVersion == version) return roster;
		return null;
	}

	private MonsterSlayerData(Map<String, Family> families, Map<String, Contact> contacts,
						   Map<String, Task> tasks, Map<String, Shop> shops) {
		this(families, contacts, tasks, shops, null);
	}

	private MonsterSlayerData(Map<String, Family> families, Map<String, Contact> contacts,
			Map<String, Task> tasks, Map<String, Shop> shops, MonsterSlayerData legacyRoster) {
		this(families, contacts, tasks, shops, legacyRoster, legacyRoster == null ? 1 : legacyRoster.rosterVersion + 1);
	}

	private MonsterSlayerData(Map<String, Family> families, Map<String, Contact> contacts,
			Map<String, Task> tasks, Map<String, Shop> shops, MonsterSlayerData legacyRoster, int version) {
		this.families = immutableMap(families);
		this.contacts = immutableMap(contacts);
		this.tasks = immutableMap(tasks);
		this.shops = immutableMap(shops);
		this.legacyRoster = legacyRoster;
		this.rosterVersion = version;
	}

	public static MonsterSlayerData loadForWorld(final World world) {
		Path path = Paths.get(world.getServer().getConfig().CONFIG_DIR,
			"defs", "extras", "MonsterSlayer.json");
		MonsterSlayerData data = load(path, new ReferenceCatalog() {
			@Override
			public boolean npcExists(int npcId) {
				return world.getServer().getEntityHandler().getNpcDef(npcId) != null;
			}

			@Override
			public boolean npcAttackable(int npcId) {
				NPCDef definition = world.getServer().getEntityHandler().getNpcDef(npcId);
				return definition != null && definition.isAttackable();
			}

			@Override
			public boolean npcSpawned(int npcId) {
				for (Npc npc : world.getNpcs()) {
					if (npc.getID() == npcId) {
						return true;
					}
				}
				return false;
			}

			@Override
			public boolean itemExists(int itemId) {
				ItemDefinition definition = world.getServer().getEntityHandler().getItemDef(itemId);
				return definition != null;
			}
		}, world.getServer().getConfig().WANT_SLAYER_TOWER_TASKS);
		LOGGER.info("Loaded {} Monster Slayer families, {} contacts, {} tasks, and {} shops from {}",
			data.families.size(), data.contacts.size(), data.tasks.size(), data.shops.size(), path);
		return data;
	}

	public static MonsterSlayerData load(Path path, ReferenceCatalog catalog) {
		return load(path, catalog, false);
	}

	/** The disabled rollout excludes active tower families and does not require their spawns. */
	public static MonsterSlayerData load(Path path, ReferenceCatalog catalog, boolean towerEnabled) {
		return load(path, catalog, towerEnabled, true);
	}

	/** Historical rosters are immutable migration inputs, never edited in place. */
	public static MonsterSlayerData loadHistorical(Path path, ReferenceCatalog catalog, boolean towerEnabled) {
		return load(path, catalog, towerEnabled, false);
	}

	private static MonsterSlayerData load(Path path, ReferenceCatalog catalog, boolean towerEnabled, boolean retirement) {
		if (path == null || catalog == null) {
			throw new IllegalArgumentException("Monster Slayer path and reference catalog are required");
		}
		try {
			String json = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
			JSONObject base = new JSONObject(json);
			MonsterSlayerData legacy = parse(base, catalog);
			if (!towerEnabled && !retirement) return legacy;
			JSONObject retiredBase = new JSONObject(json);
			JSONObject additions = new JSONObject(new String(Files.readAllBytes(
				path.resolveSibling("MonsterSlayerTower.json")), StandardCharsets.UTF_8));
			// Historical tower records must be available to validate existing v2 saves.
			// Only validate their spawn requirements when the tower is enabled.
			ReferenceCatalog historicalCatalog = towerEnabled ? catalog : new ReferenceCatalog() {
				public boolean npcExists(int id) { return id >= 863 && id <= 870 || catalog.npcExists(id); }
				public boolean npcAttackable(int id) { return id >= 863 && id <= 870 || catalog.npcAttackable(id); }
				public boolean npcSpawned(int id) { return id >= 863 && id <= 870 || catalog.npcSpawned(id); }
				public boolean itemExists(int id) { return catalog.itemExists(id); }
			};
			applyTowerAdditions(base, additions);
			MonsterSlayerData expanded = parse(base, historicalCatalog);
			expanded = new MonsterSlayerData(expanded.families, expanded.contacts, expanded.tasks, expanded.shops, legacy);
			if (!retirement) return expanded;
			applyRetirement(retiredBase);
			MonsterSlayerData retired = parse(retiredBase, catalog);
			retired = new MonsterSlayerData(retired.families, retired.contacts, retired.tasks, retired.shops, expanded);
			if (!towerEnabled) return retired;
			applyRetirement(base);
			MonsterSlayerData current = parse(base, catalog);
			MonsterSlayerData towerRetired = new MonsterSlayerData(current.families, current.contacts,
				current.tasks, current.shops, retired);
			// v1-v4 are immutable migration inputs. New release tasks start at v5.
			JSONObject release = new JSONObject(new String(Files.readAllBytes(
				path.resolveSibling("MonsterSlayerRelease.json")), StandardCharsets.UTF_8));
			applyReleaseTasks(base, release);
			MonsterSlayerData released = parse(base, catalog);
			MonsterSlayerData releaseRoster = new MonsterSlayerData(released.families, released.contacts,
                released.tasks, released.shops, towerRetired);
            // Keep existing assignments reachable while owner-authored placements are pending.
			// v5 + placement bits preserves v6-v8 and gives each new combination a stable identity.
			int placed = 0;
			if (catalog.npcSpawned(com.openrsc.server.content.monsterslayer.StirgeCombat.NPC_ID)) placed |= STIRGES;
			if (catalog.npcSpawned(com.openrsc.server.content.npccombat.ColdNpcCombat.ICE_FIEND)) placed |= FIENDS;
			if (catalog.npcSpawned(com.openrsc.server.content.npccombat.FrostSpecter.ID)) placed |= SPECTERS;
			if (catalog.npcSpawned(MonsterSlayerBossTasks.Boss.MYSTIC_BLUE_DRAGON.npcId)) placed |= MYSTIC;
			if (placed == 0) return releaseRoster;
			JSONObject stirges = placementFile(path, placed, STIRGES, "MonsterSlayerStirge.json");
			JSONObject fiends = placementFile(path, placed, FIENDS, "MonsterSlayerIceFiend.json");
			JSONObject specters = placementFile(path, placed, SPECTERS, "MonsterSlayerFrostSpecter.json");
			MonsterSlayerData previous = releaseRoster;
			// Any subset can be an earlier save. Removing a placed family remains a rollback.
			for (int mask = 1; mask <= placed; mask++) {
				if ((mask & placed) != mask) continue;
				JSONObject roster = new JSONObject(base.toString());
				if ((mask & STIRGES) != 0) applyStirges(roster, stirges);
				if ((mask & FIENDS) != 0) applyIceFiends(roster, fiends);
				if ((mask & SPECTERS) != 0) applyTowerAdditions(roster, specters);
				if ((mask & MYSTIC) != 0) {
					JSONArray contacts = roster.getJSONArray("contacts");
					for (int i = 0; i < contacts.length(); i++) {
						JSONObject contact = contacts.getJSONObject(i);
						if ("legends".equals(contact.getString("key")))
							addBoss(roster, contact, MonsterSlayerBossTasks.Boss.MYSTIC_BLUE_DRAGON);
					}
				}
				MonsterSlayerData parsed = parse(roster, catalog);
				previous = new MonsterSlayerData(parsed.families, parsed.contacts, parsed.tasks,
					parsed.shops, previous, releaseRoster.rosterVersion + mask);
			}
			return previous;
		} catch (RuntimeException ex) {
			throw new IllegalArgumentException("Invalid Monster Slayer definitions at " + path + ": "
				+ ex.getMessage(), ex);
		} catch (Exception ex) {
			throw new IllegalArgumentException("Unable to load Monster Slayer definitions at " + path, ex);
		}
	}

	private static final int STIRGES = 1, FIENDS = 2, SPECTERS = 4, MYSTIC = 8;

	private static JSONObject placementFile(Path path, int placed, int flag, String file) throws java.io.IOException {
		if ((placed & flag) == 0) return null;
		return new JSONObject(new String(Files.readAllBytes(path.resolveSibling(file)), StandardCharsets.UTF_8));
	}

	private static void applyStirges(JSONObject base, JSONObject stirges) {
		applyTowerAdditions(base, stirges);
		for (int shop=0;shop<base.getJSONArray("shops").length();shop++) {
			JSONObject row=base.getJSONArray("shops").getJSONObject(shop);
			JSONObject category=row.getJSONArray("categories").getJSONObject(0);
			category.getJSONArray("rewards").put(new JSONObject().put("key",row.getString("key")+".bug_off")
				.put("itemId",3462).put("amount",1).put("stock",20).put("restockAmount",2)
				.put("cost",new JSONObject().put("VETERAN",1)));
		}
	}

	private static void applyRetirement(JSONObject root) {
		JSONArray contacts = root.getJSONArray("contacts");
		for (int c = 0; c < contacts.length(); c++) {
			JSONObject contact = contacts.getJSONObject(c);
			for (String list : new String[]{"mandatoryTasks", "repeatableTasks"}) {
				JSONArray old = contact.getJSONArray(list), kept = new JSONArray();
				for (int i = 0; i < old.length(); i++) {
					JSONObject task = old.getJSONObject(i);
					if (!isRetiredFamily(task.getString("familyKey"))) kept.put(task);
				}
				contact.put(list, kept);
			}
			if ("legends".equals(contact.getString("key"))) {
				// Preserve the original two boss options in historical rosters.
				addBoss(root, contact, MonsterSlayerBossTasks.Boss.BALROG);
				addBoss(root, contact, MonsterSlayerBossTasks.Boss.ELDER_DRAGON);
			}
		}
	}

	private static void addBoss(JSONObject root, JSONObject contact, MonsterSlayerBossTasks.Boss boss) {
		root.getJSONArray("families").put(new JSONObject().put("key", boss.familyKey)
			.put("displayName", boss.displayName).put("npcIds", new JSONArray().put(boss.npcId)));
		contact.getJSONArray("repeatableTasks").put(new JSONObject().put("key", boss.taskKey())
			.put("familyKey", boss.familyKey).put("requiredKills", 1).put("pointReward", 80).put("weight", 1)
			.put("hazards", new JSONArray().put(boss.name())));
	}

	static boolean isRetiredFamily(String family) {
		return java.util.Arrays.asList("giant", "moss_giant", "ice_giant", "fire_giant", "ogre", "jogre", "bear").contains(family);
	}

	static MonsterSlayerData parse(JSONObject root, ReferenceCatalog catalog) {
		requireFields(root, "root", "schemaVersion", "families", "contacts", "shops");
		if (root.getInt("schemaVersion") != SCHEMA_VERSION) {
			throw new IllegalArgumentException("Unsupported schemaVersion: " + root.getInt("schemaVersion"));
		}

		LinkedHashMap<String, Family> families = parseFamilies(root.getJSONArray("families"), catalog);
		LinkedHashMap<String, Task> tasks = new LinkedHashMap<String, Task>();
		LinkedHashMap<String, Contact> contacts = parseContacts(
			root.getJSONArray("contacts"), catalog, families, tasks);
		LinkedHashMap<String, Shop> shops = parseShops(root.getJSONArray("shops"), catalog, contacts);
		return new MonsterSlayerData(families, contacts, tasks, shops);
	}

	private static void applyIceFiends(JSONObject base, JSONObject fiends) {
		applyTowerAdditions(base, fiends);
		JSONArray shops = base.getJSONArray("shops");
		for (int i = 0; i < shops.length(); i++) {
			JSONObject shop = shops.getJSONObject(i);
			String key = shop.getString("key");
			JSONArray categories = shop.getJSONArray("categories");
			for (int j = 0; j < categories.length(); j++) {
				JSONObject category = categories.getJSONObject(j);
				String id = category.getString("key");
				JSONArray rewards = category.getJSONArray("rewards");
				if (id.equals(key + ".protections")) {
					rewards.put(new JSONObject().put("key", key + ".hot_cocoa")
						.put("itemId", MyWorldItemId.HOT_COCOA).put("amount", 1).put("stock", 20)
						.put("restockAmount", 2).put("cost", new JSONObject().put("ELITE", 1)));
				} else if (id.equals("champions.equipment")) {
					rewards.put(new JSONObject().put("key", "champions.ice_fiend_claw")
						.put("itemId", MyWorldItemId.ICE_FIEND_CLAW).put("amount", 1).put("stock", 10)
						.put("restockAmount", 1).put("cost", new JSONObject().put("ELITE", 85))
						.put("ingredients", new JSONArray().put(new JSONObject()
							.put("itemId", MyWorldItemId.FIEND_TALON).put("amount", 5))));
				}
			}
		}
	}

	private static void applyTowerAdditions(JSONObject base, JSONObject expansion) {
		requireFields(expansion, "tower expansion", "schemaVersion", "additions");
		if (expansion.getInt("schemaVersion") != 1) throw new IllegalArgumentException("Unsupported tower schema");
		JSONArray additions = expansion.getJSONArray("additions");
		for (int i = 0; i < additions.length(); i++) {
			JSONObject addition = additions.getJSONObject(i);
			requireFields(addition, "tower addition", "contactKey", "beforeTaskKey", "family", "task");
			base.getJSONArray("families").put(addition.getJSONObject("family"));
			JSONObject task = addition.getJSONObject("task");
			String owner = addition.getString("contactKey");
			boolean inserted = false;
			JSONArray contacts = base.getJSONArray("contacts");
			for (int c = 0; c < contacts.length(); c++) {
				JSONObject contact = contacts.getJSONObject(c);
				if (!owner.equals(contact.getString("key"))) continue;
				JSONArray old = contact.getJSONArray("mandatoryTasks"), updated = new JSONArray();
				for (int t = 0; t < old.length(); t++) {
					JSONObject existing = old.getJSONObject(t);
					if (addition.getString("beforeTaskKey").equals(existing.getString("key"))) {
						updated.put(task); inserted = true;
					}
					updated.put(existing);
				}
				contact.put("mandatoryTasks", updated);
				JSONObject repeatable = new JSONObject(task.toString());
				repeatable.put("key", task.getString("key") + ".repeatable");
				repeatable.put("weight", 1);
				contact.getJSONArray("repeatableTasks").put(repeatable);
			}
			if (!inserted) throw new IllegalArgumentException("Unknown tower insertion point for " + owner);
		}
	}

	/** Task-only additions to existing families; never alter the historical roster files. */
	private static void applyReleaseTasks(JSONObject base, JSONObject release) {
		requireFields(release, "release tasks", "schemaVersion", "additions");
		if (release.getInt("schemaVersion") != 1) throw new IllegalArgumentException("Unsupported release task schema");
		JSONArray additions = release.getJSONArray("additions");
		for (int i = 0; i < additions.length(); i++) {
			JSONObject addition = additions.getJSONObject(i);
			requireFields(addition, "release task", "contactKey", "beforeTaskKey", "task");
			String owner = addition.getString("contactKey");
			JSONObject task = addition.getJSONObject("task");
			boolean inserted = false;
			JSONArray contacts = base.getJSONArray("contacts");
			for (int c = 0; c < contacts.length(); c++) {
				JSONObject contact = contacts.getJSONObject(c);
				if (!owner.equals(contact.getString("key"))) continue;
				JSONArray old = contact.getJSONArray("mandatoryTasks"), updated = new JSONArray();
				for (int t = 0; t < old.length(); t++) {
					JSONObject existing = old.getJSONObject(t);
					if (addition.getString("beforeTaskKey").equals(existing.getString("key"))) {
						updated.put(task); inserted = true;
					}
					updated.put(existing);
				}
				contact.put("mandatoryTasks", updated);
				contact.getJSONArray("repeatableTasks").put(new JSONObject(task.toString())
					.put("key", task.getString("key") + ".repeatable").put("weight", 1));
			}
			if (!inserted) throw new IllegalArgumentException("Unknown release insertion point for " + owner);
		}
	}

	private static LinkedHashMap<String, Family> parseFamilies(JSONArray array, ReferenceCatalog catalog) {
		LinkedHashMap<String, Family> result = new LinkedHashMap<String, Family>();
		Map<Integer, String> npcOwners = new HashMap<Integer, String>();
		for (int index = 0; index < array.length(); index++) {
			JSONObject object = array.getJSONObject(index);
			requireFields(object, "family", "key", "displayName", "npcIds");
			String key = stableKey(object.getString("key"), "family");
			String displayName = nonempty(object.getString("displayName"), "family displayName");
			JSONArray npcArray = object.getJSONArray("npcIds");
			if (npcArray.length() == 0) {
				throw new IllegalArgumentException("Family " + key + " has no NPC IDs");
			}
			List<Integer> npcIds = new ArrayList<Integer>();
			boolean spawned = false;
			for (int npcIndex = 0; npcIndex < npcArray.length(); npcIndex++) {
				int npcId = npcArray.getInt(npcIndex);
				if (!catalog.npcExists(npcId)) {
					throw new IllegalArgumentException("Family " + key + " has unknown NPC " + npcId);
				}
				if (!catalog.npcAttackable(npcId)) {
					throw new IllegalArgumentException("Family " + key + " has nonattackable NPC " + npcId);
				}
				String previousOwner = npcOwners.put(npcId, key);
				if (previousOwner != null) {
					throw new IllegalArgumentException("NPC " + npcId + " belongs to both "
						+ previousOwner + " and " + key);
				}
				npcIds.add(npcId);
				spawned |= catalog.npcSpawned(npcId);
			}
			if (!spawned) {
				throw new IllegalArgumentException("Family " + key + " has no active spawn");
			}
			putUnique(result, key, new Family(key, displayName, npcIds), "family");
		}
		if (result.isEmpty()) {
			throw new IllegalArgumentException("Monster Slayer requires families");
		}
		return result;
	}

	private static LinkedHashMap<String, Contact> parseContacts(JSONArray array, ReferenceCatalog catalog,
			Map<String, Family> families, Map<String, Task> allTasks) {
		if (array.length() != MonsterSlayerChallenge.values().length) {
			throw new IllegalArgumentException("Monster Slayer requires exactly six contacts");
		}
		LinkedHashMap<String, Contact> result = new LinkedHashMap<String, Contact>();
		Set<Integer> contactNpcIds = new HashSet<Integer>();
		Set<MonsterSlayerChallenge> challenges = new HashSet<MonsterSlayerChallenge>();
		for (int index = 0; index < array.length(); index++) {
			JSONObject object = array.getJSONObject(index);
			requireFields(object, "contact", "key", "npcId", "challenge", "requiredRank",
				"awardedRank", "mandatoryTasks", "repeatableTasks");
			String key = stableKey(object.getString("key"), "contact");
			int npcId = object.getInt("npcId");
			if (!catalog.npcExists(npcId) || !catalog.npcSpawned(npcId)) {
				throw new IllegalArgumentException("Contact " + key + " has unknown/unspawned NPC " + npcId);
			}
			if (!contactNpcIds.add(npcId)) {
				throw new IllegalArgumentException("Duplicate contact NPC " + npcId);
			}
			MonsterSlayerChallenge challenge = MonsterSlayerChallenge.fromKey(object.getString("challenge"));
			MonsterSlayerRank requiredRank = MonsterSlayerRank.fromKey(object.getString("requiredRank"));
			MonsterSlayerRank awardedRank = MonsterSlayerRank.fromKey(object.getString("awardedRank"));
			if (!challenges.add(challenge)) {
				throw new IllegalArgumentException("Duplicate contact challenge " + challenge);
			}
			MonsterSlayerRank expectedRequired = MonsterSlayerRank.fromCode(challenge.getCode() + 1);
			MonsterSlayerRank expectedAwarded = MonsterSlayerRank.fromCode(challenge.getCode() + 2);
			if (requiredRank != expectedRequired || awardedRank != expectedAwarded) {
				throw new IllegalArgumentException("Contact " + key + " breaks the rank/challenge ladder");
			}
			List<Task> mandatory = parseTasks(object.getJSONArray("mandatoryTasks"), false,
				key, families, allTasks);
			List<Task> repeatable = parseTasks(object.getJSONArray("repeatableTasks"), true,
				key, families, allTasks);
			if (mandatory.isEmpty() || repeatable.isEmpty()) {
				throw new IllegalArgumentException("Contact " + key + " requires mandatory and repeatable tasks");
			}
			putUnique(result, key, new Contact(key, npcId, challenge, requiredRank, awardedRank,
				mandatory, repeatable), "contact");
		}
		return result;
	}

	private static List<Task> parseTasks(JSONArray array, boolean repeatable, String contactKey,
			Map<String, Family> families, Map<String, Task> allTasks) {
		List<Task> result = new ArrayList<Task>();
		for (int index = 0; index < array.length(); index++) {
			JSONObject object = array.getJSONObject(index);
			requireTaskFields(object, repeatable);
			String key = stableKey(object.getString("key"), "task");
			if (!key.startsWith(contactKey + ".")) {
				throw new IllegalArgumentException("Task " + key + " is not namespaced to " + contactKey);
			}
			String familyKey = stableKey(object.getString("familyKey"), "family reference");
			if (!families.containsKey(familyKey)) {
				throw new IllegalArgumentException("Task " + key + " references unknown family " + familyKey);
			}
			String displayName = object.has("displayName")
				? nonempty(object.getString("displayName"), "task displayName") : null;
			int requiredKills = positiveBounded(object.getInt("requiredKills"), MAX_TASK_KILLS,
				"requiredKills for " + key);
			long pointReward = positiveBounded(object.getLong("pointReward"), MAX_TASK_POINTS,
				"pointReward for " + key);
			int weight = repeatable
				? positiveBounded(object.getInt("weight"), MAX_TASK_WEIGHT, "weight for " + key)
				: 0;
			if (repeatable && weight != 1) {
				throw new IllegalArgumentException("Repeatable task " + key + " must use equal launch weight 1");
			}
			List<MonsterSlayerHazard> hazards = new ArrayList<MonsterSlayerHazard>();
			JSONArray hazardArray = object.has("hazards") ? object.getJSONArray("hazards") : new JSONArray();
			for (int hazardIndex = 0; hazardIndex < hazardArray.length(); hazardIndex++) {
				MonsterSlayerHazard hazard = MonsterSlayerHazard.fromKey(hazardArray.getString(hazardIndex));
				if (hazards.contains(hazard)) throw new IllegalArgumentException("Task " + key + " repeats hazard " + hazard);
				hazards.add(hazard);
			}
			Task task = new Task(key, familyKey, displayName, requiredKills, pointReward, weight, repeatable, hazards);
			putUnique(allTasks, key, task, "task");
			result.add(task);
		}
		return result;
	}

	private static void requireTaskFields(JSONObject object, boolean repeatable) {
		List<String> fields = new ArrayList<String>();
		fields.add("key");
		fields.add("familyKey");
		if (object.has("displayName")) fields.add("displayName");
		fields.add("requiredKills");
		fields.add("pointReward");
		if (repeatable) fields.add("weight");
		if (object.has("hazards")) fields.add("hazards");
		requireFields(object, repeatable ? "repeatable task" : "mandatory task",
			fields.toArray(new String[fields.size()]));
	}

	private static LinkedHashMap<String, Shop> parseShops(JSONArray array, ReferenceCatalog catalog, Map<String, Contact> contacts) {
		if (array.length() != MonsterSlayerChallenge.values().length) {
			throw new IllegalArgumentException("Monster Slayer requires exactly six shops");
		}
		LinkedHashMap<String, Shop> result = new LinkedHashMap<String, Shop>();
		Set<MonsterSlayerChallenge> challengeOwners = new HashSet<MonsterSlayerChallenge>();
		Set<String> categoryKeys = new HashSet<String>();
		Set<String> rewardKeys = new HashSet<String>();
		Set<String> capacityKeys = new HashSet<String>();
		for (int shopIndex = 0; shopIndex < array.length(); shopIndex++) {
			JSONObject object = array.getJSONObject(shopIndex);
			requireFields(object, "shop", "key", "challenge", "categories", "capacityUpgrade");
			String key = stableKey(object.getString("key"), "shop");
			MonsterSlayerChallenge challenge = MonsterSlayerChallenge.fromKey(object.getString("challenge"));
			if (!challengeOwners.add(challenge)) {
				throw new IllegalArgumentException("Duplicate shop challenge " + challenge);
			}
			JSONArray categoryArray = object.getJSONArray("categories");
			if (categoryArray.length() == 0) {
				throw new IllegalArgumentException("Shop " + key + " has no categories");
			}
			List<Category> categories = new ArrayList<Category>();
			for (int categoryIndex = 0; categoryIndex < categoryArray.length(); categoryIndex++) {
				JSONObject category = categoryArray.getJSONObject(categoryIndex);
				requireFields(category, "category", "key", "label", "iconItemId", "rewards");
				String categoryKey = stableKey(category.getString("key"), "category");
				if (!categoryKeys.add(categoryKey)) {
					throw new IllegalArgumentException("Duplicate category " + categoryKey);
				}
				String label = nonempty(category.getString("label"), "category label");
				int iconItemId = category.getInt("iconItemId");
				if (!catalog.itemExists(iconItemId)) {
					throw new IllegalArgumentException("Category " + categoryKey + " has unknown icon " + iconItemId);
				}
				JSONArray rewardArray = category.getJSONArray("rewards");
				if (rewardArray.length() == 0) {
					throw new IllegalArgumentException("Category " + categoryKey + " has no rewards");
				}
				List<Reward> rewards = new ArrayList<Reward>();
				for (int rewardIndex = 0; rewardIndex < rewardArray.length(); rewardIndex++) {
					JSONObject reward = rewardArray.getJSONObject(rewardIndex);
					if (reward.has("ingredients"))
						requireFields(reward, "reward", "key", "itemId", "amount", "cost", "stock", "restockAmount", "ingredients");
					else requireFields(reward, "reward", "key", "itemId", "amount", "cost", "stock", "restockAmount");
					String rewardKey = stableKey(reward.getString("key"), "reward");
					if (!rewardKeys.add(rewardKey)) {
						throw new IllegalArgumentException("Duplicate reward " + rewardKey);
					}
					int itemId = reward.getInt("itemId");
					if (!catalog.itemExists(itemId) || isForbiddenDragonArmor(itemId)) {
						throw new IllegalArgumentException("Reward " + rewardKey + " has forbidden/unknown item " + itemId);
					}
					int amount = positiveBounded(reward.getInt("amount"), MAX_REWARD_AMOUNT,
						"amount for " + rewardKey);
					MonsterSlayerCost cost = parseCost(reward.getJSONObject("cost"));
					MonsterSlayerChallenge supplyTier = gimmickSupplyTier(itemId);
					if (supplyTier != null) {
						// The same full-charge protection is sold in every shop, paid
						// only with its monster's currency, not the host shop's tier.
						if (amount != 1 || reward.has("ingredients") || !hasOnly(cost, supplyTier))
							throw new IllegalArgumentException("Gimmick supplies require one full item and source-tier currency only");
					} else cost.validateForShop(challenge, true);
					List<MonsterSlayerDefinitions.Ingredient> ingredients = new ArrayList<MonsterSlayerDefinitions.Ingredient>();
					if (reward.has("ingredients")) {
						JSONArray materials = reward.getJSONArray("ingredients");
						if (materials.length() < 1 || materials.length() > 3 || !hasOnly(cost, challenge))
							throw new IllegalArgumentException("Assembly requires 1-3 ingredients and source-tier currency only");
						Set<Integer> materialIds = new HashSet<Integer>();
						for (int m = 0; m < materials.length(); m++) {
							JSONObject material = materials.getJSONObject(m);
							requireFields(material, "ingredient", "itemId", "amount");
							int id = material.getInt("itemId");
							if (id < 0 || id > 32767 || id == itemId || !catalog.itemExists(id) || !materialIds.add(id))
								throw new IllegalArgumentException("Invalid/duplicate ingredient for " + rewardKey);
							ingredients.add(new MonsterSlayerDefinitions.Ingredient(id,
								positiveBounded(material.getInt("amount"), MAX_REWARD_AMOUNT, "ingredient amount")));
						}
					}
					int stock = positiveBounded(reward.getInt("stock"), 10_000, "stock for " + rewardKey);
					int restock = positiveBounded(reward.getInt("restockAmount"), stock, "restock for " + rewardKey);
					rewards.add(new Reward(rewardKey, itemId, amount, cost, stock, restock, ingredients));
				}
				categories.add(new Category(categoryKey, label, iconItemId, rewards));
			}
			JSONObject upgrade = object.getJSONObject("capacityUpgrade");
			requireFields(upgrade, "capacity upgrade", "key", "cost");
			MonsterSlayerCost upgradeCost = parseCost(upgrade.getJSONObject("cost"));
			long requiredCapacityCost = mandatoryCapacityUpgradeCost(challenge, contacts);
			if (!hasOnly(upgradeCost, challenge)
				|| upgradeCost.get(challenge) != requiredCapacityCost) {
				throw new IllegalArgumentException("Invalid capacity upgrade cost for " + key);
			}
			String capacityKey = stableKey(upgrade.getString("key"), "capacity upgrade");
			if (!capacityKeys.add(capacityKey) || !capacityKey.equals(key + ".capacity")) {
				throw new IllegalArgumentException("Invalid/duplicate capacity upgrade key " + capacityKey);
			}
			putUnique(result, key, new Shop(key, challenge, categories,
				new MonsterSlayerDefinitions.CapacityUpgrade(capacityKey, upgradeCost)), "shop");
		}
		return result;
	}

	private static MonsterSlayerChallenge gimmickSupplyTier(int itemId) {
		switch (itemId) {
			case GiantFrogCombat.SOLVENT_ITEM_ID: return MonsterSlayerChallenge.FLEDGLING;
			case CockatriceCombat.EYE_DROPS_ID: return MonsterSlayerChallenge.INITIATE;
			case BansheeCombat.EARPLUGS_ID: return MonsterSlayerChallenge.VETERAN;
            case com.openrsc.server.content.monsterslayer.StirgeCombat.BUG_OFF: return MonsterSlayerChallenge.VETERAN;
			case MyWorldItemId.HOT_COCOA:
			case TerrorDogCombat.TREATS_ID: return MonsterSlayerChallenge.ELITE;
			case DarkBeastCombat.WIPE_ID: return MonsterSlayerChallenge.CHAMPION;
			default: return null;
		}
	}

	private static boolean hasOnly(MonsterSlayerCost cost, MonsterSlayerChallenge required) {
		for (MonsterSlayerChallenge challenge : MonsterSlayerChallenge.values()) {
			if (challenge != required && cost.get(challenge) != 0L) return false;
		}
		return true;
	}

	/**
	 * Approved fixed prices: expanding the roster must not raise backpack costs.
	 */
	static long mandatoryCapacityUpgradeCost(MonsterSlayerChallenge challenge, Map<String, Contact> contacts) {
		switch (challenge) {
		case FLEDGLING: return 84L;
		case INITIATE: return 148L;
		case VETERAN: return 138L;
		case ELITE: return 110L;
		case CHAMPION: return 268L;
		case HERO: return 282L;
		default: throw new IllegalArgumentException("Unknown backpack challenge " + challenge);
		}
	}

	private static MonsterSlayerCost parseCost(JSONObject object) {
		EnumMap<MonsterSlayerChallenge, Long> amounts =
			new EnumMap<MonsterSlayerChallenge, Long>(MonsterSlayerChallenge.class);
		Iterator<String> keys = object.keys();
		while (keys.hasNext()) {
			String key = keys.next();
			MonsterSlayerChallenge challenge = MonsterSlayerChallenge.fromKey(key);
			if (amounts.put(challenge, object.getLong(key)) != null) {
				throw new IllegalArgumentException("Duplicate cost component " + key);
			}
		}
		return MonsterSlayerCost.of(amounts);
	}

	private static boolean isForbiddenDragonArmor(int itemId) {
		return itemId == ItemId.DRAGON_SCALE_MAIL.id()
			|| itemId == ItemId.DRAGON_PLATE_MAIL_BODY.id()
			|| itemId == ItemId.DRAGON_PLATE_MAIL_TOP.id()
			|| itemId == ItemId.DRAGON_PLATE_MAIL_LEGS.id()
			|| itemId == ItemId.DRAGON_SCALE_MAIL_LEGS.id()
			|| itemId == ItemId.DRAGON_SCALE_MAIL_TOP.id();
	}

	private static void requireFields(JSONObject object, String owner, String... expected) {
		Set<String> remaining = new HashSet<String>();
		Iterator<String> keys = object.keys();
		while (keys.hasNext()) {
			remaining.add(keys.next());
		}
		for (String field : expected) {
			if (!remaining.remove(field)) {
				throw new IllegalArgumentException(owner + " is missing " + field);
			}
		}
		if (!remaining.isEmpty()) {
			throw new IllegalArgumentException(owner + " has unsupported fields " + remaining);
		}
	}

	private static String stableKey(String value, String owner) {
		if (value == null || !STABLE_KEY.matcher(value).matches()) {
			throw new IllegalArgumentException("Invalid " + owner + " key: " + value);
		}
		return value;
	}

	private static String nonempty(String value, String owner) {
		if (value == null || value.trim().isEmpty()) {
			throw new IllegalArgumentException(owner + " must not be empty");
		}
		return value;
	}

	private static int positiveBounded(int value, int maximum, String owner) {
		if (value <= 0 || value > maximum) {
			throw new IllegalArgumentException(owner + " outside 1.." + maximum + ": " + value);
		}
		return value;
	}

	private static long positiveBounded(long value, long maximum, String owner) {
		if (value <= 0L || value > maximum) {
			throw new IllegalArgumentException(owner + " outside 1.." + maximum + ": " + value);
		}
		return value;
	}

	private static <T> void putUnique(Map<String, T> values, String key, T value, String owner) {
		if (values.put(key, value) != null) {
			throw new IllegalArgumentException("Duplicate " + owner + " key " + key);
		}
	}

	private static <T> Map<String, T> immutableMap(Map<String, T> values) {
		return Collections.unmodifiableMap(new LinkedHashMap<String, T>(values));
	}

	public Family getFamily(String key) {
		return families.get(key);
	}

	public Contact getContact(String key) {
		return contacts.get(key);
	}

	public Task getTask(String key) {
		return tasks.get(key);
	}

	public Shop getShop(String key) {
		return shops.get(key);
	}

	public List<Family> getFamilies() {
		return Collections.unmodifiableList(new ArrayList<Family>(families.values()));
	}

	public List<Contact> getContacts() {
		return Collections.unmodifiableList(new ArrayList<Contact>(contacts.values()));
	}

	public List<Contact> getContactsInChallengeOrder() {
		List<Contact> ordered = new ArrayList<Contact>();
		for (int code = 0; code < MonsterSlayerChallenge.values().length; code++) {
			MonsterSlayerChallenge challenge = MonsterSlayerChallenge.fromCode(code);
			for (Contact contact : contacts.values()) {
				if (contact.getChallenge() == challenge) {
					ordered.add(contact);
					break;
				}
			}
		}
		return Collections.unmodifiableList(ordered);
	}

	public List<Task> getTasks() {
		return Collections.unmodifiableList(new ArrayList<Task>(tasks.values()));
	}

	public List<Shop> getShops() {
		return Collections.unmodifiableList(new ArrayList<Shop>(shops.values()));
	}

	public interface ReferenceCatalog {
		boolean npcExists(int npcId);

		boolean npcAttackable(int npcId);

		boolean npcSpawned(int npcId);

		boolean itemExists(int itemId);
	}
}
