package com.openrsc.server.content;

import com.openrsc.server.constants.Skill;
import com.openrsc.server.content.status.ActiveStatusEntry;
import com.openrsc.server.event.rsc.DuplicationStrategy;
import com.openrsc.server.event.rsc.GameTickEvent;
import com.openrsc.server.model.combat.CombatParticipantSnapshot;
import com.openrsc.server.model.combat.CombatStyle;
import com.openrsc.server.model.combat.CombatHarmNature;
import com.openrsc.server.model.combat.DamageRequest;
import com.openrsc.server.model.combat.DamageResult;
import com.openrsc.server.model.entity.KillType;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.update.HitSplat;
import com.openrsc.server.model.combat.PlayerPvpCombat;
import com.openrsc.server.model.combat.dot.PeriodicEffectProvenance;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.model.entity.update.CombatEffect;
import com.openrsc.server.net.rsc.ActionSender;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One fire per target. The dragon's own breath has a separate lifecycle. */
public final class Burn {
    public static final int MAX_LEVEL = 6, STAGE_TICKS = 6, INTERVAL = 2;
    public static final int PULSES = STAGE_TICKS / INTERVAL;
    private static final String STATE = "shared_burn_state", EVENT = "shared_burn_event";

    // Stable effects, never equipment instance IDs or cast IDs.
    public enum Effect { ELDER_ARMOR, WEAPON, SPELL, AMMUNITION }

    private Burn() {}

    private static final class Contribution {
        final UUID id;
        final CombatParticipantSnapshot session;
        final Effect effect;
        final int level;

        final PeriodicEffectProvenance provenance;

        Contribution(Mob source, Effect effect, int level) {
            this.id = source.getUUID();
            provenance = source.isPlayer() ? PeriodicEffectProvenance.player(id)
                : PeriodicEffectProvenance.npc(id, source.getCombatLifecycle());
            this.session = CombatParticipantSnapshot.capture(source);
            this.effect = effect;
            this.level = level;
        }

        Mob resolve(Mob target) {
            Mob source = session.resolve();
            return eligible(source, target, effect) ? source : null;
        }
    }

    private static boolean eligible(Mob source, Mob target, Effect effect) {
        if (source == null || target == null || source == target
                || source.isRemoved() || target.isRemoved() || source.killed || target.killed
                || source.getLevel(Skill.HITS.id()) <= 0 || target.getLevel(Skill.HITS.id()) <= 0
                || !source.sharesSpatialDomain(target)) return false;
        if (source instanceof Npc) {
            return effect == Effect.SPELL && target instanceof Player && ((Player)target).loggedIn()
                && !((Npc)source).isRespawning() && !((Player)target).isInvisibleTo(source)
                && !((Player)target).isInvulnerableTo(source);
        }
        if (!((Player)source).loggedIn()) return false;
        if (!(target instanceof Player)) return true;
        CombatStyle style = effect == Effect.SPELL ? CombatStyle.MAGIC
            : effect == Effect.AMMUNITION ? CombatStyle.RANGED : CombatStyle.MELEE;
        return PlayerPvpCombat.eligible((Player)source, (Player)target, style);
    }

    /** Latest valid contributor owns damage, strongest sets the base level. */
    public static final class State {
        private final List<Contribution> sources = new ArrayList<>();
        private final CombatParticipantSnapshot targetLife;
        private int level, pulses;

        private State(Mob target) { targetLife = CombatParticipantSnapshot.capture(target); }

        public int getPulsesRemaining() { return pulses; }
        public PeriodicEffectProvenance getProvenance() {
            return sources.get(sources.size()-1).provenance;
        }

        private void recalculate(boolean refresh) {
            int base = 0;
            for (Contribution c : sources) base = Math.max(base, c.level);
            int maximum = Math.min(MAX_LEVEL, base + sources.size() - 1);
            level = refresh ? maximum : Math.min(level, maximum);
            if (refresh) pulses = PULSES;
        }

        private Player armor(Mob target, boolean adjacent) {
            for (int i=sources.size()-1; i>=0; i--) {
                Contribution c = sources.get(i);
                if (c.effect != Effect.ELDER_ARMOR) continue;
                Player wearer = (Player)c.resolve(target);
                if (wearer != null && wearer.hasFullElderGreenDragonSet()
                        && (!adjacent || wearer.withinRange(target, 1))) return wearer;
            }
            return null;
        }
    }

    public static int level(Mob target) {
        State state = target.getAttribute(STATE, null);
        return state == null ? 0 : state.level;
    }

    static boolean weakened(Mob target) {
        State state = target.getAttribute(STATE, null);
        return state != null && state.targetLife.matches(target) && state.armor(target, false) != null;
    }

    public static void apply(Mob source, Mob target, Effect effect, int level) {
        if (effect == null || level < 1 || level > MAX_LEVEL)
            throw new IllegalArgumentException("Invalid burn level");
        if (!eligible(source, target, effect)) return;
        synchronized (target) {
            Object marker = target.getAttribute(EVENT, null);
            Pulse event = marker instanceof Pulse ? (Pulse)marker : null;
            State state = target.getAttribute(STATE, null);
            if (event == null && state != null) {
                for (GameTickEvent candidate : target.getWorld().getServer().getGameEventHandler().getEvents())
                    if (candidate instanceof Pulse && candidate.getOwner()==target && candidate.isRunning()) {
                        event = (Pulse)candidate;
                        break;
                    }
            }
            if (event == null || !event.isRunning()) {
                event = new Pulse(target);
                if (!target.getWorld().getServer().getGameEventHandler().add(event)) return;
                state = null;
            }
            target.setAttribute(EVENT, event);
            if (state == null || !state.targetLife.matches(target)) state = new State(target);
            state.sources.removeIf(c -> c.resolve(target) == null);
            for (int i=0; i<state.sources.size(); i++) {
                Contribution old = state.sources.get(i);
                if (old.id.equals(source.getUUID()) && old.effect == effect) {
                    level = Math.max(level, old.level);
                    state.sources.remove(i);
                    break;
                }
            }
            state.sources.add(new Contribution(source, effect, level));
            state.recalculate(true);
            target.setAttribute(STATE, state);
        }
        notifyHud(target);
    }

    public static void clear(Mob target) {
        if (target == null) return;
        synchronized (target) {
            Object event = target.getAttribute(EVENT, null);
            if (event instanceof Pulse) ((Pulse)event).stop();
            target.removeAttribute(EVENT);
            if (target.getAttribute(STATE, null) == null) return;
            target.removeAttribute(STATE);
        }
        notifyHud(target);
    }

    private static void notifyHud(Mob target) {
        if (target instanceof Player && ((Player)target).loggedIn() && !target.isRemoved())
            ActionSender.sendActivePotionEffects((Player)target);
    }

    public static void appendStatus(Player player, List<ActiveStatusEntry> statuses) {
        State state = player.getAttribute(STATE, null);
        Object event = player.getAttribute(EVENT, null);
        if (state == null || !(event instanceof Pulse) || state.level <= 0) return;
        long next = ((Pulse)event).getTicksBeforeRun();
        long stage = (next <= 0 ? INTERVAL : next) + (state.pulses - 1L) * INTERVAL;
        long total = stage + (state.level - 1L) * STAGE_TICKS;
        int tick = player.getConfig().GAME_TICK;
        statuses.add(ActiveStatusEntry.burn(state.level, (int)((stage*tick+999)/1000),
            (int)((total*tick+999)/1000)));
    }

    static void npcPulse(Npc owner, Player target, int damage) {
        DamageRequest request = DamageRequest.resolvedLegacy(owner,target,DamageRequest.SourceCategory.DOT,
                "spell-burn",damage)
            .periodicProvenance(PeriodicEffectProvenance.npc(owner.getUUID(),owner.getCombatLifecycle()))
            .style(CombatStyle.MAGIC).harmNature(CombatHarmNature.NONMAGICAL)
            .hitSplatType(HitSplat.TYPE_BURN).build();
        DamageResult result = target.getWorld().getServer().getResolvedDamageTransaction().apply(request);
        ActionSender.sendStat(target,Skill.HITS.id());
        if (result.isTargetTerminal()) {
            owner.setKillType(KillType.MAGIC);
            target.killedBy(owner);
        }
    }

    private static final class Pulse extends GameTickEvent {
        private final Mob target;
        Pulse(Mob target) {
            // The target marker enforces uniqueness. A stopped event can still be in the
            // scheduler when a fresh fire is lit during the same tick.
            super(target.getWorld(), target, INTERVAL, "Shared Burn", DuplicationStrategy.ALLOW_MULTIPLE);
            this.target = target;
        }

        @Override public void run() {
            if (target.getAttribute(EVENT, null) != this) { stop(); return; }
            State state = target.getAttribute(STATE, null);
            if (state == null || !state.targetLife.matches(target)) { clear(target); return; }
            boolean changed = state.sources.removeIf(c -> c.resolve(target) == null);
            if (state.sources.isEmpty()) { clear(target); return; }
            if (changed) state.recalculate(false);
            Mob owner = state.sources.get(state.sources.size()-1).resolve(target);
            if (owner == null) { clear(target); return; }
            Player wearer = state.armor(target, true);
            target.getUpdateFlags().setCombatEffect(new CombatEffect(target, CombatEffect.BURN_PULSE));
            ElderGreenDragonArmorEffect.pulse(owner, wearer, target, state.level);
            if (target.getAttribute(STATE, null) != state) return;
            if (target.getLevel(Skill.HITS.id()) <= 0) { clear(target); return; }
            if (--state.pulses == 0) {
                if (--state.level == 0) { clear(target); return; }
                state.pulses = PULSES;
                changed = true;
            }
            if (changed) notifyHud(target);
        }
    }
}
