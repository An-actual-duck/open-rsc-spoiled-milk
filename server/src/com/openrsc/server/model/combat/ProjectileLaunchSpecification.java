package com.openrsc.server.model.combat;

import com.openrsc.server.content.ElementalImpact;
import com.openrsc.server.event.rsc.DuplicationStrategy;
import com.openrsc.server.model.entity.npc.NpcMagicElement;

/**
 * Immutable producer-owned parameters for one delayed projectile launch.
 *
 * <p>The specification describes already-decided launch facts. It does not
 * calculate damage, spend resources, award experience, decide impact
 * eligibility, or own projectile settlement.</p>
 */
public final class ProjectileLaunchSpecification {
	/** Stable current producer identities and their broader event families. */
	public enum Producer {
		PLAYER_BOW("player-bow", "player-bow-projectile",
			ProjectileLaunchSnapshot.Kind.DAMAGING,
			ProjectileImpactPolicy.PLAYER_DAMAGE),
		PLAYER_THROWN("player-thrown", "player-thrown-projectile",
			ProjectileLaunchSnapshot.Kind.DAMAGING,
			ProjectileImpactPolicy.PLAYER_DAMAGE),
		PLAYER_SHURIKEN("player-shuriken", "player-shuriken-projectile",
			ProjectileLaunchSnapshot.Kind.DAMAGING,
			ProjectileImpactPolicy.PLAYER_DAMAGE),
		PLAYER_MAGIC("player-magic", "player-magic-projectile",
			ProjectileLaunchSnapshot.Kind.DAMAGING,
			ProjectileImpactPolicy.PLAYER_DAMAGE),
		PLAYER_IBAN_MAGIC("player-iban-magic", "iban-magic-projectile",
			ProjectileLaunchSnapshot.Kind.DAMAGING,
			ProjectileImpactPolicy.PLAYER_DAMAGE),
		CANNON("cannon", "cannon-projectile",
			ProjectileLaunchSnapshot.Kind.DAMAGING,
			ProjectileImpactPolicy.PLAYER_DAMAGE),
		NPC_RANGED("npc-ranged", "npc-ranged-projectile",
			ProjectileLaunchSnapshot.Kind.DAMAGING,
			ProjectileImpactPolicy.NPC_DAMAGE),
		NPC_MAGIC("npc-magic", "npc-magic-projectile",
			ProjectileLaunchSnapshot.Kind.DAMAGING,
			ProjectileImpactPolicy.NPC_DAMAGE),
		NPC_COMPATIBILITY("npc-compatibility",
			"npc-compatibility-projectile",
			ProjectileLaunchSnapshot.Kind.DAMAGING,
			ProjectileImpactPolicy.NPC_DAMAGE),
		LEGACY_NPC_RANGED("legacy-npc-ranged", "npc-ranged-projectile",
			ProjectileLaunchSnapshot.Kind.DAMAGING,
			ProjectileImpactPolicy.NPC_DAMAGE),
		SUMMON_RANGED("summon-ranged", "summon-ranged-projectile",
			ProjectileLaunchSnapshot.Kind.DAMAGING,
			ProjectileImpactPolicy.SUMMON_DAMAGE),
		SUMMON_MAGIC("summon-magic", "summon-magic-projectile",
			ProjectileLaunchSnapshot.Kind.DAMAGING,
			ProjectileImpactPolicy.SUMMON_DAMAGE),
		SUMMON_COMPATIBILITY("summon-compatibility",
			"summon-compatibility-projectile",
			ProjectileLaunchSnapshot.Kind.DAMAGING,
			ProjectileImpactPolicy.SUMMON_DAMAGE),
		ADMIN_DEBUG("admin-debug", "admin-debug-projectile",
			ProjectileLaunchSnapshot.Kind.DAMAGING,
			ProjectileImpactPolicy.ADMIN_DAMAGE),
		COMPATIBILITY("positional-compatibility", "compatibility-projectile",
			ProjectileLaunchSnapshot.Kind.DAMAGING,
			ProjectileImpactPolicy.POSITIONAL_COMPATIBILITY_DAMAGE),
		MAGIC_SCRIPTED_EFFECT("magic-scripted-effect", "custom-projectile",
			ProjectileLaunchSnapshot.Kind.SCRIPTED_EFFECT,
			ProjectileImpactPolicy.SCRIPTED_MAGIC),
		LEGENDS_HOLY_WATER("legends-holy-water", "custom-projectile",
			ProjectileLaunchSnapshot.Kind.SCRIPTED_EFFECT,
			ProjectileImpactPolicy.LEGENDS_HOLY_WATER),
		GNOME_BALL("gnome-ball", "ball-projectile",
			ProjectileLaunchSnapshot.Kind.BENIGN_EFFECT,
			ProjectileImpactPolicy.GNOME_BALL),
		BENIGN_COMPATIBILITY("benign-compatibility", "benign-projectile",
			ProjectileLaunchSnapshot.Kind.BENIGN_EFFECT,
			ProjectileImpactPolicy.BENIGN_COMPATIBILITY_CLEANUP);

		private final String key;
		private final String familyKey;
		private final ProjectileLaunchSnapshot.Kind kind;
		private final ProjectileImpactPolicy impactPolicy;

		Producer(final String key, final String familyKey,
				final ProjectileLaunchSnapshot.Kind kind,
				final ProjectileImpactPolicy impactPolicy) {
			this.key = key;
			this.familyKey = familyKey;
			this.kind = kind;
			this.impactPolicy = impactPolicy;
		}

		public String getKey() {
			return key;
		}

		public String getFamilyKey() {
			return familyKey;
		}

		public ProjectileLaunchSnapshot.Kind getKind() {
			return kind;
		}

		public ProjectileImpactPolicy getImpactPolicy() {
			return impactPolicy;
		}
	}

  private final AttackCommitment attackCommitment;
  private final AttackRoll attackRoll;
  private final com.openrsc.server.content.GodCrossbowEffects.Shot godCrossbowShot;
	private final boolean automaticTarget;
	private final Producer producer;
	private final int proposedDamage;
	private final int attackType;
	private final boolean shouldChase;
	private final int poisonWeaponId;
	private final int windAccuracyDebuffPercent;
	private final int waterMaxHitDebuffPercent;
	private final int earthAttackSpeedDebuffPercent;
	private final int fireDefenseDebuffPercent;
	private final int projectileType;
	private final int impactEffectType;
	private final boolean showProjectile;
	private final com.openrsc.server.model.entity.player.PrayerCatalog.GodLine npcMagicGodLine;
	private final NpcMagicElement magicElement;
	private final int startleProcChancePercent;
	private final int acidPoisonPower;
	private final int frostbiteProcChancePercent;
	private final int splinterProcChancePercent;
	private final ElementalImpact impact;
	public ElementalImpact getElementalImpact() { return impact; }
	private final boolean bloodSpell;
	private final int thunderSpireTier;
	private final double thunderSpirePower;
	private final int dragonBreathDamage;
	private final DuplicationStrategy duplicationStrategy;

	private ProjectileLaunchSpecification(final Builder builder) {
    this.attackCommitment = builder.attackCommitment;
    this.attackRoll =
        (builder.attackRoll == null
                ? AttackRoll.normal(builder.proposedDamage)
                : builder.attackRoll)
            .committed(attackCommitment);
    this.godCrossbowShot = builder.godCrossbowShot;
    this.automaticTarget = builder.automaticTarget;
    this.producer = builder.producer;
    this.proposedDamage = attackCommitment.resolveDamage(builder.proposedDamage);
		this.attackType = builder.attackType;
		this.shouldChase = builder.shouldChase;
		this.poisonWeaponId = builder.poisonWeaponId;
		this.windAccuracyDebuffPercent = builder.impact == null ? builder.windAccuracyDebuffPercent : 0;
		this.waterMaxHitDebuffPercent = builder.impact == null ? builder.waterMaxHitDebuffPercent : 0;
		this.earthAttackSpeedDebuffPercent = builder.impact == null ? builder.earthAttackSpeedDebuffPercent : 0;
		this.fireDefenseDebuffPercent = builder.impact == null ? builder.fireDefenseDebuffPercent : 0;
		this.projectileType = builder.projectileType;
		this.impactEffectType = builder.impactEffectType;
		this.showProjectile = builder.showProjectile;
		this.npcMagicGodLine = builder.npcMagicGodLine;
		this.magicElement = builder.magicElement;
		this.startleProcChancePercent = builder.impact == null ? builder.startleProcChancePercent : 0;
		this.acidPoisonPower = builder.impact == null ? builder.acidPoisonPower : 0;
		this.frostbiteProcChancePercent = builder.impact == null ? builder.frostbiteProcChancePercent : 0;
		this.splinterProcChancePercent = builder.impact == null ? builder.splinterProcChancePercent : 0;
		this.impact = builder.impact;
		this.bloodSpell = builder.bloodSpell;
		this.thunderSpireTier = builder.thunderSpireTier;
		this.thunderSpirePower = builder.thunderSpirePower;
		this.dragonBreathDamage = builder.dragonBreathDamage;
		this.duplicationStrategy = builder.duplicationStrategy;
	}

	public static Builder builder(final Producer producer,
			final int proposedDamage, final int attackType) {
		return new Builder(producer, proposedDamage, attackType);
	}

  public AttackCommitment getAttackCommitment() {
    return attackCommitment;
  }

  public com.openrsc.server.content.GodCrossbowEffects.Shot getGodCrossbowShot() { return godCrossbowShot; }

  public AttackRoll getAttackRoll() {
    return attackRoll;
  }

	/** Automatic collateral must recheck new party/clan relationships at impact. */
    public boolean isAutomaticTarget() { return automaticTarget; }

	public Producer getProducer() {
		return producer;
	}

	public String getProducerKey() {
		return producer.getKey();
	}

	public String getFamilyKey() {
		return producer.getFamilyKey();
	}

	public ProjectileLaunchSnapshot.Kind getKind() {
		return producer.getKind();
	}

	public ProjectileImpactPolicy getImpactPolicy() {
		return producer.getImpactPolicy();
	}

	public int getProposedDamage() {
		return proposedDamage;
	}

	public int getAttackType() {
		return attackType;
	}

	public boolean shouldChase() {
		return shouldChase;
	}

	public int getPoisonWeaponId() {
		return poisonWeaponId;
	}

	public int getWindAccuracyDebuffPercent() {
		return windAccuracyDebuffPercent;
	}

	public int getWaterMaxHitDebuffPercent() {
		return waterMaxHitDebuffPercent;
	}

	public int getEarthAttackSpeedDebuffPercent() {
		return earthAttackSpeedDebuffPercent;
	}

	public int getFireDefenseDebuffPercent() {
		return fireDefenseDebuffPercent;
	}

	public int getProjectileType() {
		return projectileType;
	}

	public int getImpactEffectType() {
		return impactEffectType;
	}

	public boolean shouldShowProjectile() {
		return showProjectile;
	}

	public NpcMagicElement getMagicElement() {
		return magicElement;
	}

	public int getStartleProcChancePercent() {
		return startleProcChancePercent;
	}

	public int getAcidPoisonPower() {
		return acidPoisonPower;
	}

	public int getFrostbiteProcChancePercent() {
		return frostbiteProcChancePercent;
	}

	public int getSplinterProcChancePercent() {
		return splinterProcChancePercent;
	}

	public boolean isBloodSpell() {
		return bloodSpell;
	}

	public int getThunderSpireTier() { return thunderSpireTier; }
	public double getThunderSpirePower() { return thunderSpirePower; }
	public int getDragonBreathDamage() {
		return dragonBreathDamage;
	}

	public DuplicationStrategy getDuplicationStrategy() {
		return duplicationStrategy;
	}

	public com.openrsc.server.model.entity.player.PrayerCatalog.GodLine getNpcMagicGodLine() { return npcMagicGodLine; }

	public static final class Builder {
    private AttackCommitment attackCommitment = AttackCommitment.normal();
    private AttackRoll attackRoll;
    private com.openrsc.server.content.GodCrossbowEffects.Shot godCrossbowShot;
		private final Producer producer;
		private final int proposedDamage;
		private final int attackType;
		private boolean shouldChase = true;
		private int poisonWeaponId = -1;
		private int windAccuracyDebuffPercent;
		private int waterMaxHitDebuffPercent;
		private int earthAttackSpeedDebuffPercent;
		private boolean automaticTarget;
		private int fireDefenseDebuffPercent;
		private int projectileType;
		private int impactEffectType;
		private boolean showProjectile = true;
		private com.openrsc.server.model.entity.player.PrayerCatalog.GodLine npcMagicGodLine;
		private NpcMagicElement magicElement = NpcMagicElement.NONE;
		private int startleProcChancePercent;
		private int acidPoisonPower;
		private int frostbiteProcChancePercent;
		private int splinterProcChancePercent;
		private ElementalImpact impact;
		public Builder elementalImpact(ElementalImpact value) {
			if (value != null && producer != Producer.PLAYER_MAGIC && producer != Producer.NPC_MAGIC)
				throw new IllegalArgumentException("Direct magic required");
			this.impact = value;
			return this;
		}
		private boolean bloodSpell;
		private int thunderSpireTier;
		private double thunderSpirePower;
		private int dragonBreathDamage;
		private DuplicationStrategy duplicationStrategy =
			DuplicationStrategy.ONE_PER_MOB;

		private Builder(final Producer producer, final int proposedDamage,
				final int attackType) {
			if (producer == null) {
				throw new IllegalArgumentException("producer cannot be null");
			}
			this.producer = producer;
			this.proposedDamage = proposedDamage;
			this.attackType = attackType;
			this.projectileType = attackType;
		}

    public Builder attackCommitment(AttackCommitment value) {
      this.attackCommitment = java.util.Objects.requireNonNull(value);
      return this;
    }

    public Builder godCrossbowShot(com.openrsc.server.content.GodCrossbowEffects.Shot value) { this.godCrossbowShot=value; return this; }

    public Builder attackRoll(AttackRoll value) {
      this.attackRoll = java.util.Objects.requireNonNull(value);
      return this;
    }

        public Builder npcMagicGodLine(com.openrsc.server.model.entity.player.PrayerCatalog.GodLine value) {
            if (producer != Producer.NPC_MAGIC && value != null) throw new IllegalArgumentException("NPC Magic alignment on another producer");
            npcMagicGodLine = value; return this;
        }

        public Builder automaticTarget(final boolean automaticTarget) {
            this.automaticTarget = automaticTarget;
            return this;
        }

		public Builder chase(final boolean shouldChase) {
			this.shouldChase = shouldChase;
			return this;
		}

		public Builder poisonWeaponId(final int poisonWeaponId) {
			this.poisonWeaponId = poisonWeaponId;
			return this;
		}

		public Builder elementalDebuffs(
				final int windAccuracyDebuffPercent,
				final int waterMaxHitDebuffPercent,
				final int earthAttackSpeedDebuffPercent,
				final int fireDefenseDebuffPercent) {
			this.windAccuracyDebuffPercent = windAccuracyDebuffPercent;
			this.waterMaxHitDebuffPercent = waterMaxHitDebuffPercent;
			this.earthAttackSpeedDebuffPercent = earthAttackSpeedDebuffPercent;
			this.fireDefenseDebuffPercent = fireDefenseDebuffPercent;
			return this;
		}

		public Builder presentation(final int projectileType,
				final int impactEffectType, final boolean showProjectile) {
			this.projectileType = projectileType;
			this.impactEffectType = impactEffectType;
			this.showProjectile = showProjectile;
			return this;
		}

		public Builder magicElement(final NpcMagicElement magicElement) {
			this.magicElement = magicElement == null
				? NpcMagicElement.NONE : magicElement;
			return this;
		}

		public Builder dualElementProcs(
				final int startleProcChancePercent,
				final int acidPoisonPower,
				final int frostbiteProcChancePercent,
				final int splinterProcChancePercent) {
			this.startleProcChancePercent = startleProcChancePercent;
			this.acidPoisonPower = acidPoisonPower;
			this.frostbiteProcChancePercent = frostbiteProcChancePercent;
			this.splinterProcChancePercent = splinterProcChancePercent;
			return this;
		}

		public Builder bloodSpell(final boolean bloodSpell) {
			this.bloodSpell = bloodSpell;
			return this;
		}
		public Builder thunderSpire(int tier, double spellPower) {
			if (tier < 0 || tier > 3 || !Double.isFinite(spellPower) || spellPower < 0)
				throw new IllegalArgumentException("Invalid Thunder Spire launch");
			this.thunderSpireTier = tier;
			this.thunderSpirePower = spellPower;
			return this;
		}

		public Builder dragonBreathDamage(final int dragonBreathDamage) {
			this.dragonBreathDamage = dragonBreathDamage;
			return this;
		}

		public Builder duplicationStrategy(
				final DuplicationStrategy duplicationStrategy) {
			if (duplicationStrategy == null) {
				throw new IllegalArgumentException(
					"duplicationStrategy cannot be null");
			}
			this.duplicationStrategy = duplicationStrategy;
			return this;
		}

		public ProjectileLaunchSpecification build() {
			return new ProjectileLaunchSpecification(this);
		}
	}
}
