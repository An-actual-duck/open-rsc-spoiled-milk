package com.openrsc.server.plugins.custom.myworld.tutorial;

import com.openrsc.server.content.IslandSlayerTask;
import com.openrsc.server.content.SemiTutorialIsland;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;

import static com.openrsc.server.plugins.Functions.multi;
import static com.openrsc.server.plugins.Functions.npcsay;

final class SlayerLesson {
    private SlayerLesson() { }

    static void teach(Player player, Npc npc) {
        if (!SemiTutorialIsland.active(player)) return;
        int kills = IslandSlayerTask.progress(player);
        boolean finished = kills == IslandSlayerTask.REQUIRED;
        if (finished) {
            if (!IslandSlayerTask.claim(player)) {
                npcsay(player, npc, "I couldn't add the coin to your Slayer balance.",
                    "Your task is still complete. Try me again later.");
                return;
            }
            npcsay(player, npc, "Ten down! Here's your Fledgling coin.",
                "It's not much, but it's all I can offer.",
                "It'll help get you started on the mainland.",
                "There's always more work if you're keen.");
        } else if (kills == IslandSlayerTask.NONE) {
            npcsay(player, npc, "Fancy trying your hand at Monster Slayer?",
                "We've got a rat problem down this ladder.",
                "Slay 10 Sickly Half Dead Rats for one Fledgling coin.",
                "You can take the job as often as you like.");
        } else {
            int left = IslandSlayerTask.REQUIRED - kills;
            npcsay(player, npc, "You've got " + left + (left == 1 ? " rat" : " rats") + " left to slay.");
        }

        boolean onTask = !finished && kills != IslandSlayerTask.NONE;
        while (SemiTutorialIsland.active(player)) {
            int choice = multi(player, npc,
                onTask ? "I'll get back to those rats" : finished ? "I'll take another task" : "I'll take the task",
                "How does the Slayer Guild work?", "How do I upgrade my satchel?",
                "Where's the Fledgling master?", "That's all for now");
            switch (choice) {
                case 0:
                    if (!onTask && IslandSlayerTask.accept(player)) {
                        npcsay(player, npc, "Slay 10 Sickly Half Dead Rats down in the mine.",
                            "Come back for your coin when you're done.",
                            "Keep the tails. The other tutors have uses for them.");
                    }
                    return;
                case 1:
                    npcsay(player, npc, "A Slayer master gives you a monster and a number to slay.",
                        "Finish the task to earn Slayer coins.",
                        "Complete the master's required tasks to move up a rank.",
                        "My rats are just practice. Your rank starts on the mainland.");
                    break;
                case 2:
                    npcsay(player, npc, "Take your Slayer coins to a Slayer shop associate.",
                        "Each one can stitch more room into your satchel once.",
                        "Start in Falador and get the upgrades in order.");
                    break;
                case 3:
                    npcsay(player, npc, "Look for Hobart at the Rising Sun in Falador.",
                        "He's the Fledgling master. Ask him for work.",
                        "If he's thirsty, the barmaid sells Rising Sun ale.");
                    break;
                default:
                    return;
            }
        }
    }
}
