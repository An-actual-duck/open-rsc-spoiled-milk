package com.openrsc.server.net;

import com.openrsc.server.Server;
import com.openrsc.server.database.struct.PlayerLoginData;
import com.openrsc.server.util.rsc.DataConversions;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.concurrent.TimeUnit;

public final class DiscordAccountEntryFixture {
    public static void main(String[] args) throws Exception {
        com.openrsc.server.ServerConfiguration configuration =
            com.openrsc.server.config.ServerConfigurationLoader.load("myworld.conf").getLegacyConfiguration();
        require("127.0.0.1".equals(configuration.SERVER_BIND_ADDRESS)
            && "browser_spike_dev".equals(configuration.DB_NAME) && !configuration.WANT_EMAIL
            && configuration.WANT_PACKET_REGISTER && !configuration.WANT_DISCORD_BOT, "private email-free fixture");
        Server server = Server.startServer("myworld.conf");
        java.lang.reflect.Field discord = Server.class.getDeclaredField("discordService");
        discord.setAccessible(true);
        try {
            long now = System.currentTimeMillis();
            int first = registerFixture(server, "pairfirst", now);
            int second = registerFixture(server, "pairsecond", now);
            require(server.getDatabase().createPlayer("aliasuser", "", DataConversions.hashPassword("classic_pass", null),
                now / 1000, "127.0.0.1") > 0, "pre-existing normalized password fixture");
            DiscordAccountRequests state = new DiscordAccountRequests(server);
            long verified = 854572312534562139L;
            long other = 854572312534562139L + 1;
            String pending = state.issuePairing(first, "real.name", now);
            require(state.claimPairing(pending, verified, "other.name", now) == 0, "typed identity must match");
            require(state.claimPairing(pending, verified, "real.name", now) == first, "correct sender consumes code");
            require(state.claimPairing(pending, other, "real.name", now) == 0, "no reuse");
            require(state.linkedPlayerId(verified) == first && state.linkedDiscordId(first) == verified, "stored real Discord ID");
            require("pairfirst".equals(server.getDatabase().usernameFromId(first)), "Discord receipts and reset resolve the linked character name");
            require(state.claimPairing(state.issuePairing(first, "", now), other, "real.name", now) == 0, "cannot replace existing link");
            require(state.claimPairing(state.issuePairing(second, "", now), verified, "real.name", now) == 0, "cannot reuse a linked Discord ID");
            require(state.claimPairing(state.issuePairing(second, "", now), other, "any.name", now + 601000) == 0, "expired link");
            require(state.claimPairing(state.issuePairing(second, "", now), other, "any.name", now) == second, "signed-in account pairing");
            require(state.acceptRequestFrom("192.0.2.1", now) && !state.acceptRequestFrom("192.0.2.1", now), "IP limiter");
            String challenge = state.issueReset(verified, first, now);
            require(!challenge.isEmpty() && state.issueReset(verified, first, now).isEmpty(), "linked account DM limiter");
            require(state.claimReset(other, challenge, now) == 0, "other Discord ID cannot confirm");
            require(state.claimReset(verified, "wrongchallenge", now) == 0, "bad confirmation");
            require(state.claimReset(verified, challenge, now) == first, "confirmation from linked account");
            require(state.claimReset(verified, challenge, now) == 0, "confirmation can only be used once");
            PlayerLoginData before = server.getDatabase().getPlayerLoginData("pairfirst");
            require("pairfirst".equals(before.username), "reset DMs use the character name from the login record");
            require(!state.replacePassword(other, before, "replacement", now + 60_000), "unlinked Discord cannot rotate password");
            require(state.replacePassword(verified, before, "temporary123", now + 60_000), "linked Discord rotates password");
            require(!state.replacePassword(verified, before, "replacement", now + 60_000), "old hash cannot overwrite password");
            PlayerLoginData after = server.getDatabase().getPlayerLoginData("pairfirst");
            require(!DataConversions.checkPassword("previous123", after.salt, after.password), "old password rejected");
            require(DataConversions.checkPassword("temporary123", after.salt, after.password), "temporary password accepted");
            String expired = DataConversions.hashTemporaryPassword("expired", after.salt, System.currentTimeMillis() - 1);
            require(!DataConversions.checkPassword("expired", after.salt, expired), "expired temporary password rejected");
            require(!DataConversions.checkPassword("temporary123", after.salt, "discord-reset:invalid"), "invalid expiry rejected");
            System.out.println("PASS verified account pairing, DM request limits, one-time confirmation, and expiring credential on SQLite");
            Files.write(Paths.get("..", "fixture-ready"), new byte[]{1});
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(45);
            while (!Files.exists(Paths.get("..", "STOP")) && System.nanoTime() < deadline) {
                if (server.getDiscordService() == null && Files.exists(Paths.get("..", "enable-discord-fixture"))) {
                    discord.set(server, new DiscordService(server) {
                        @Override public boolean accountBotAvailable() { return true; }
                        @Override public String issueAccountPairing(int playerId, String discordName) {
                            return state.issuePairing(playerId, discordName, System.currentTimeMillis());
                        }
                        @Override public void requestAccountRecovery(String username, String ip) { }
                    });
                    Files.write(Paths.get("..", "discord-fixture-ready"), new byte[]{1});
                }
                Thread.sleep(50);
            }
        } finally {
            discord.set(server, null);
            Server.closeProcess(1, "Local account fixture complete");
            while (server.isRunning()) {
                server.checkShutdown();
                Thread.sleep(100);
            }
        }
        System.exit(0);
    }

    private static int registerFixture(Server server, String name, long now) {
        return server.getDatabase().createPlayer(name, "", DataConversions.hashPassword("previous123", null),
            now / 1000, "127.0.0.1");
    }

    private static void require(boolean condition, String line) {
        if (!condition) throw new AssertionError(line);
    }
}
