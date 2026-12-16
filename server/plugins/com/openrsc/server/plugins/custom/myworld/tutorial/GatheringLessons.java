package com.openrsc.server.plugins.custom.myworld.tutorial;

import com.openrsc.server.content.SemiTutorialIsland;
import com.openrsc.server.model.entity.npc.Npc;
import com.openrsc.server.model.entity.player.Player;

import static com.openrsc.server.plugins.Functions.multi;
import static com.openrsc.server.plugins.Functions.npcsay;

enum GatheringLessons {
    FISHING(IslandRewards.FISHING, "fishing",
        new String[]{"See any ripples by the dock when you arrived?",
            "Head back through the Curator's office and equip the rod on the dock.",
            "Fish beside it and bring me five raw shrimp for some Fishing XP."},
        "Do I need a net or bait?",
        new String[]{"Just equip your fishing rod and click the fishing spot.",
            "Examine a spot to see what lives there."},
        "What's different about the rods?",
        new String[]{"Better wood makes a higher tier of rod.",
            "Higher tiers let you catch bigger fish, but the little ones can slip away.",
            "Keep your old rod if you still want shrimp."}),
    HARVESTING(IslandRewards.HARVESTING, "harvesting",
        new String[]{"Those ferns are more than just scenery.",
            "Equip the Tin shears beside me and harvest the ferns nearby.",
            "Bring me five fern leaves for some Harvesting XP."},
        "How do I know which shears I need?",
        new String[]{"Try harvesting the plant. It'll tell you if you need better shears.",
            "Your Harvesting level determines which shears you can equip."},
        "What else can I harvest?",
        new String[]{"Try flax for bowstrings, or gather ingredients for potions.",
            "The Harvesting guide lists the shears you'll need."});

    private final IslandRewards reward;
    private final String introKey;
    private final String[] intro, firstAnswer, secondAnswer;
    private final String firstQuestion, secondQuestion;

    GatheringLessons(IslandRewards reward, String key, String[] intro, String firstQuestion,
                     String[] firstAnswer, String secondQuestion, String[] secondAnswer) {
        this.reward = reward;
        this.introKey = "semi_tut_" + key + "_intro";
        this.intro = intro;
        this.firstQuestion = firstQuestion;
        this.firstAnswer = firstAnswer;
        this.secondQuestion = secondQuestion;
        this.secondAnswer = secondAnswer;
    }

    void teach(Player player, Npc npc) {
        if (!SemiTutorialIsland.active(player)) return;
        if (!player.getCache().hasKey(introKey)) {
            npcsay(player, npc, intro);
            player.getCache().store(introKey, true);
        }
        while (SemiTutorialIsland.active(player)) {
            int choice = multi(player, npc, "Tell me about the trade", firstQuestion, secondQuestion,
                "Where do I get started?", "That's all for now");
            if (choice == 0) {
                reward.offer(player, npc);
                return;
            }
            if (choice == 1) npcsay(player, npc, firstAnswer);
            else if (choice == 2) npcsay(player, npc, secondAnswer);
            else if (choice == 3) npcsay(player, npc, intro);
            else return;
        }
    }
}
