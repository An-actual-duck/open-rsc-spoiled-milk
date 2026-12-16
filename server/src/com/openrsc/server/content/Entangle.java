package com.openrsc.server.content;

import com.openrsc.server.content.monsterslayer.MysticDragonArmor;
import com.openrsc.server.content.status.ActiveStatusEntry;
import com.openrsc.server.event.rsc.DuplicationStrategy;
import com.openrsc.server.event.rsc.GameTickEvent;
import com.openrsc.server.model.combat.CombatParticipantSnapshot;
import com.openrsc.server.model.combat.CombatStyle;
import com.openrsc.server.model.combat.PlayerPvpCombat;
import com.openrsc.server.model.entity.Mob;
import com.openrsc.server.model.entity.player.Player;
import com.openrsc.server.net.rsc.ActionSender;
import java.util.List;
import java.util.UUID;

/** Movement only. A single target-wide recovery window prevents alternating roots. */
public final class Entangle extends GameTickEvent {
    private static final String KEY = "wood_entangle";
    public static final int RECOVERY = 5;
    private final UUID caster;
    private final Mob target;
    private final CombatParticipantSnapshot ownerLife, targetLife;
    private final int drain;
    private int ticks;

    private Entangle(Player player, Mob target, int tier) {
        super(target.getWorld(),target,1,"Entangle and Sap",DuplicationStrategy.ALLOW_MULTIPLE);
        caster = player.getUUID();
        this.target = target;
        ownerLife = CombatParticipantSnapshot.capture(player);
        targetLife = CombatParticipantSnapshot.capture(target);
        ticks = tier*2+1;
        drain = tier == 3 ? 2 : 1;
    }

    static void apply(Player player, Mob target, int tier) {
        if (tier<1 || tier>3 || MysticDragonArmor.worn(target)) return;
        Entangle previous=target.getAttribute(KEY,null);
        if (previous!=null && previous.targetLife.matches(target) && previous.isRunning()) return;
        Entangle root=new Entangle(player,target,tier);
        if (!root.valid(player) || !target.getWorld().getServer().getGameEventHandler().add(root)) return;
        target.setAttribute(KEY,root);
        root.updateHud();
    }

    private boolean valid(Player source) {
        return ownerLife.matches(source) && targetLife.matches(target)
            && ElementalImpact.live(source) && ElementalImpact.live(target)
            && source.sharesSpatialDomain(target) && !MysticDragonArmor.worn(target)
            && (!(target instanceof Player) || PlayerPvpCombat.eligible(source,(Player)target,CombatStyle.MAGIC));
    }

    public static boolean rooted(Mob target) {
        Entangle root=target.getAttribute(KEY,null);
        return root!=null && root.ticks>0 && root.isRunning() && root.targetLife.matches(target)
            && !MysticDragonArmor.worn(target);
    }

    public static void clear(Mob target) {
        Entangle root=target.getAttribute(KEY,null);
        if (root!=null) {
            target.removeAttribute(KEY);
            root.stop();
            root.updateHud();
        }
    }

    private void updateHud() {
        if (target instanceof Player && ((Player)target).loggedIn() && !target.isRemoved())
            ActionSender.sendActivePotionEffects((Player)target);
    }

    public static void appendStatus(Player p,List<ActiveStatusEntry> entries) {
        Entangle root=p.getAttribute(KEY,null);
        if (root!=null && rooted(p)) entries.add(ActiveStatusEntry.entangle(root.drain,
            (root.ticks*p.getConfig().GAME_TICK+999)/1000));
    }

    @Override public void run() {
        if (target.getAttribute(KEY,null)!=this) { stop(); return; }
        if (!targetLife.matches(target) || !ElementalImpact.live(target)) { clear(target); return; }
        if (ticks>0) {
            Player source=getWorld().getPlayerByUUID(caster);
            if (valid(source)) {
                int dealt=ElementalImpact.damage(source,null,target,drain,"wood-sap",getUUID());
                if (ElementalImpact.live(source)) Leach.heal(source,dealt,1.0);
                if (target.getAttribute(KEY,null)!=this) return;
                ticks--;
            } else ticks=0;
            if (ticks==0) updateHud();
        } else if (--ticks<=-RECOVERY) clear(target);
    }
}
