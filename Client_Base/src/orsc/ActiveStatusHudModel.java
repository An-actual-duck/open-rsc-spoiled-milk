package orsc;

import com.openrsc.client.entityhandling.defs.ClericEffectRankDef;
import com.openrsc.client.entityhandling.defs.ClericSpellDef;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Bounded client presentation state for mixed potion and Cleric statuses. */
public final class ActiveStatusHudModel {
  private List<StoredEntry> entries = Collections.emptyList();
  private int overflowCount;

  public synchronized void replace(
      ActiveStatusPacketDecoder.DecodedSnapshot decoded,
      ClericSpellbookCatalog catalog,
      long nowMillis) {
    if (decoded == null || catalog == null) {
      clear();
      return;
    }
    boolean useEnrichment =
        decoded.isEnriched() && validateCatalogEnrichment(decoded.getEntries(), catalog);
    ArrayList<StoredEntry> next = new ArrayList<StoredEntry>(decoded.getEntries().size());
    for (ActiveStatusPacketDecoder.Entry entry : decoded.getEntries()) {
      long durationMillis = saturatingMultiply(entry.getRemainingSeconds(), 1_000L);
      long expiresAtMillis = saturatingAdd(nowMillis, durationMillis);
      if (expiresAtMillis <= nowMillis) {
        continue;
      }
      ClericSpellDef spell =
          useEnrichment && entry.getIdentityKind() == 1
              ? catalog.get(entry.getStableIdentity())
              : null;
      next.add(new StoredEntry(entry, expiresAtMillis, spell));
    }
    entries = Collections.unmodifiableList(next);
    overflowCount = Math.max(0, decoded.getOverflowCount());
  }

  private boolean validateCatalogEnrichment(
      List<ActiveStatusPacketDecoder.Entry> decoded, ClericSpellbookCatalog catalog) {
    for (ActiveStatusPacketDecoder.Entry entry : decoded) {
      if (entry.getIdentityKind() == 0 || entry.getIdentityKind() == 2) {
        continue;
      }
      ClericSpellDef spell = catalog.get(entry.getStableIdentity());
      ClericEffectRankDef rank = spell == null ? null : spell.getEffectRank(entry.getRank());
      if (spell == null
          || rank == null
          || spell.getSpellbookIconItemId() != entry.getIconItemId()
          || rank.getCounterKind() != entry.getCounterKind()
          || entry.getRemainingCounter() > rank.getInitialCounter()) {
        return false;
      }
    }
    return true;
  }

  public synchronized Snapshot snapshot(long nowMillis) {
    compact(nowMillis);
    ArrayList<Row> rows = new ArrayList<Row>(entries.size());
    for (StoredEntry stored : entries) {
      long seconds = Math.max(0L, (stored.expiresAtMillis - nowMillis + 999L) / 1_000L);
      rows.add(
          new Row(
              stored.packet.getIconItemId(),
              seconds,
              stored.packet.getIdentityKind(),
              stored.packet.getStableIdentity(),
              stored.packet.getRank(),
              stored.packet.getCounterKind(),
              stored.packet.getCounterKind() == 3
                  ? (int)Math.max(1, stored.packet.getRemainingCounter() - (stored.packet.getRemainingSeconds() - seconds))
                  : stored.packet.getRemainingCounter(),
              stored.spell));
    }
    return new Snapshot(rows, overflowCount);
  }

  private void compact(long nowMillis) {
    ArrayList<StoredEntry> retained = null;
    for (int index = 0; index < entries.size(); index++) {
      StoredEntry entry = entries.get(index);
      if (entry.expiresAtMillis <= nowMillis) {
        if (retained == null) {
          retained = new ArrayList<StoredEntry>(entries.subList(0, index));
        }
      } else if (retained != null) {
        retained.add(entry);
      }
    }
    if (retained != null) {
      entries = Collections.unmodifiableList(retained);
    }
  }

  public synchronized void clear() {
    entries = Collections.emptyList();
    overflowCount = 0;
  }

  private static long saturatingMultiply(long left, long right) {
    if (left > Long.MAX_VALUE / right) {
      return Long.MAX_VALUE;
    }
    return left * right;
  }

  private static long saturatingAdd(long left, long right) {
    if (right > Long.MAX_VALUE - left) {
      return Long.MAX_VALUE;
    }
    return left + right;
  }

  private static String roman(int rank) {
    String[] thousands = {"", "M", "MM"};
    String[] hundreds = {"", "C", "CC"};
    String[] tens = {"", "X", "XX", "XXX", "XL", "L", "LX", "LXX", "LXXX", "XC"};
    String[] ones = {"", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX"};
    return thousands[Math.min(2, rank / 1_000)]
        + hundreds[rank / 100 % 10]
        + tens[rank / 10 % 10]
        + ones[rank % 10];
  }

  private static final class StoredEntry {
    private final ActiveStatusPacketDecoder.Entry packet;
    private final long expiresAtMillis;
    private final ClericSpellDef spell;

    private StoredEntry(
        ActiveStatusPacketDecoder.Entry packet, long expiresAtMillis, ClericSpellDef spell) {
      this.packet = packet;
      this.expiresAtMillis = expiresAtMillis;
      this.spell = spell;
    }
  }

  public static final class Snapshot {
    private final List<Row> rows;
    private final int overflowCount;

    private Snapshot(List<Row> rows, int overflowCount) {
      this.rows = Collections.unmodifiableList(rows);
      this.overflowCount = overflowCount;
    }

    public List<Row> getRows() {
      return rows;
    }

    public int getOverflowCount() {
      return overflowCount;
    }
  }

  public static final class Row {
    private final int iconItemId;
    private final long remainingSeconds;
    private final int identityKind;
    private final int stableIdentity;
    private final int rank;
    private final int counterKind;
    private final int remainingCounter;
    private final ClericSpellDef clericSpell;

    private Row(
        int iconItemId,
        long remainingSeconds,
        int identityKind,
        int stableIdentity,
        int rank,
        int counterKind,
        int remainingCounter,
        ClericSpellDef clericSpell) {
      this.iconItemId = iconItemId;
      this.remainingSeconds = remainingSeconds;
      this.identityKind = identityKind;
      this.stableIdentity = stableIdentity;
      this.rank = rank;
      this.counterKind = counterKind;
      this.remainingCounter = remainingCounter;
      this.clericSpell = clericSpell;
    }

    public int getIconItemId() {
      return iconItemId;
    }

    public long getRemainingSeconds() {
      return remainingSeconds;
    }

    public boolean isCleric() {
      return identityKind == 1 && clericSpell != null;
    }

    public boolean isTutorialPrayerPractice() {
      // Reserved item identity for the tutorial practice status's fallback icon.
      return identityKind == 0 && stableIdentity == 385;
    }

    public boolean isEntangled() {
      return identityKind == 2 && stableIdentity == 10;
    }

    public boolean countsAttacks() {
      return identityKind == 2 && (stableIdentity == 11 || stableIdentity == 12);
    }

    public boolean isBurn() {
      return identityKind == 2 && stableIdentity == 9;
    }

    public boolean isCombatHazard() {
      return (identityKind == 2 && stableIdentity != 12) || (identityKind == 0 && (stableIdentity == 3466 || stableIdentity == 3330));
    }

    public List<String> getSlayerHoverLines() {
      String title = getSlayerHoverText();
      if (title == null) return null;
      String detail = null;
      if (identityKind == 2) {
        switch (stableIdentity) {
          case 10: detail = "Rooted. Lose " + rank + " HP each tick to the caster. You can still attack."; break;
          case 11: detail = "Your next attack will be lost."; break;
          case 12: detail = "You can attack normally. Stagger cannot affect you until recovery ends."; break;
          case 9:
            return java.util.Arrays.asList(title, rank + " damage every two ticks.",
                "Loses a level every three hits.",
                "Goes out in about " + remainingCounter + (remainingCounter == 1 ? " second." : " seconds."));
          case 1: detail = "You can't attack. Drink Slime Solvent to clear the spit."; break;
          case 2: detail = "Freezes your legs briefly and blocks attacks. Apply Eye Drops."; break;
          case 3: detail = "You can't move, attack or use items. Drink Slime Solvent before fighting."; break;
          case 4: case 5: case 6:
            detail = "Delays attacks by " + (stableIdentity - 3) + (stableIdentity == 4 ? " tick." : " ticks.")
                + " Thawing potions reduce Slow."; break;
          case 8: detail = "Delays attacks by five ticks and dispels thawing potions. Drink hot cocoa."; break;
        }
      } else {
        switch (stableIdentity) {
          case 3330: detail = "Lightning is about to strike. Use a Static discharge wipe to clear all marks."; break;
          case 3466: detail = "You bleed and heal the attacking stirges. Spray Bug Off to clear all bites."; break;
          case 3462: detail = "Prevents Stirge Bites."; break;
          case 3478: detail = "Prevents Fiend's Chill. Ordinary Slow is unaffected."; break;
          case 3318: detail = "Protects against Slimy Spit and Sticky Flesh."; break;
          case 3321: detail = "Prevents Stony Glare."; break;
          case 3324: detail = "Blocks Banshee Wail."; break;
          case 3327: detail = "Prevents Feeding Frenzy."; break;
        }
      }
      return detail == null ? Collections.singletonList(title) : java.util.Arrays.asList(title, detail);
    }

    public String getSlayerHoverText() {
      if (isEntangled()) return "Entangle and Sap";
      if (countsAttacks()) return stableIdentity == 11 ? "Stagger" : "Stagger recovery";
      if (isBurn()) return "Burn " + rank;
      if (identityKind == 0 && stableIdentity == 3466) return "Stirge Bite";
      if (identityKind == 0 && stableIdentity == 3462) return "Bug Off";
      if (identityKind == 2 && stableIdentity == 8) return "Fiend's Chill";
      if (identityKind == 0 && stableIdentity == 3478) return "Hot Cocoa";
      if (identityKind == 2 && stableIdentity == 4) return "Slow 1";
      if (identityKind == 2 && stableIdentity == 5) return "Slow 2";
      if (identityKind == 2 && stableIdentity == 6) return "Slow 3";
      if (identityKind == 0 && stableIdentity == 3318) return "Slime Solvent";
      if (identityKind == 0 && stableIdentity == 3321) return "Eye Drops";
      if (identityKind == 0 && stableIdentity == 3324) return "Wax earplugs";
      if (identityKind == 0 && stableIdentity == 3327) return "Dog Treats";
      if (identityKind == 0 && stableIdentity == 3330) return "Static Charge";
      if (identityKind == 2 && stableIdentity == 2) return "Stony Glare";
      if (identityKind == 2 && stableIdentity == 3) return "Sticky Flesh";
      return identityKind == 2 && stableIdentity == 1 ? "Slimy Spit" : null;
    }

    public int getStableIdentity() {
      return stableIdentity;
    }

    public int getRank() {
      return rank;
    }

    public int getRemainingCounter() {
      return remainingCounter;
    }

    public String getCounterBadge() {
      if (isBurn()) return Integer.toString(rank);
      return isCleric()
              && (clericSpell.getEffectRank(rank).getPresentationKind()
                  == ClericBlessingContract.BLESSING_PRESENTATION
                  || clericSpell.getEffectRank(rank).getPresentationKind()
                  == ClericBlessingContract.HOSTILE_PRESENTATION)
          ? "P" + rank
          : counterKind == 1
              ? remainingCounter + "H"
              : counterKind == 2 ? remainingCounter + "P" : "";
    }

    public String getClericHoverText() {
      if (!isCleric()) {
        return null;
      }
      ClericEffectRankDef effectRank = clericSpell.getEffectRank(rank);
      String prefix = clericSpell.getName() + " P" + rank + " — ";
      String counter =
          counterKind == 1
              ? " — " + remainingCounter + " protected hits remaining"
              : counterKind == 2 ? " — " + remainingCounter + " healing pulses remaining" : "";
      switch (effectRank.getPresentationKind()) {
        case ClericBlessingContract.BLESSING_PRESENTATION:
        case ClericBlessingContract.HOSTILE_PRESENTATION:
          return prefix + effectRank.describeComponents();
        case 1:
          return prefix + effectRank.getPrimaryMagnitude() + " Hits per pulse" + counter;
        case 2:
          return prefix
              + effectRank.getPrimaryMagnitude()
              + "% chance to raise offense roll by "
              + effectRank.getSecondaryMagnitude();
        case 3:
          return prefix + effectRank.getPrimaryMagnitude() + "% reduction" + counter;
        case 4:
          return prefix + effectRank.getPrimaryMagnitude() + "% direct damage";
        case 5:
          return prefix + effectRank.getPrimaryMagnitude() + "% direct damage reflected";
        case 6:
          return prefix
              + effectRank.getPrimaryMagnitude()
              + "% lifesteal until "
              + effectRank.getSecondaryMagnitude()
              + "% Hits";
        case 7:
        default:
          return prefix + effectRank.getPrimaryMagnitude() + "% faster passive regeneration";
      }
    }

    public List<String> getClericHoverLines() {
      if (!isCleric()) return null;
      int presentation=clericSpell.getEffectRank(rank).getPresentationKind();
      if (presentation!=ClericBlessingContract.BLESSING_PRESENTATION
          && presentation!=ClericBlessingContract.HOSTILE_PRESENTATION) return null;
      ArrayList<String> lines = new ArrayList<String>();
      lines.add(clericSpell.getName() + " P" + rank);
      String previous=null;
      for(com.openrsc.client.entityhandling.defs.ClericComponentDef c:clericSpell.getEffectRank(rank).getComponents()) {
        if(c.getName().equals(previous)) {
          int last=lines.size()-1;
          lines.set(last,lines.get(last)+"; "+ClericBlessingContract.describeComponentDetail(c.getKind(),c.getMagnitude(),c.getParameter1(),c.getParameter2()));
        } else lines.add(c.describe());
        previous=c.getName();
      }
      return Collections.unmodifiableList(lines);
    }

    public String getClericIconAssetKey() {
      return isCleric() ? clericSpell.getIconAssetKey() : "";
    }
  }
}
