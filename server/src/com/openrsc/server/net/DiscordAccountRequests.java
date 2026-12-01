package com.openrsc.server.net;

import com.openrsc.server.Server;
import com.openrsc.server.database.JDBCDatabase;
import com.openrsc.server.database.struct.PlayerLoginData;
import com.openrsc.server.util.rsc.DataConversions;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

final class DiscordAccountRequests {
    private static final int MAX_PENDING = 4096;
    private static final long EXPIRY = TimeUnit.MINUTES.toMillis(10);
    private static final long IP_COOLDOWN = TimeUnit.SECONDS.toMillis(20);
    private static final long ACCOUNT_COOLDOWN = TimeUnit.MINUTES.toMillis(2);
    private static final long RESET_COOLDOWN = TimeUnit.MINUTES.toMillis(10);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789";

    private final Server server;
    private final Map<String, Pairing> pairings = new HashMap<>();
    private final Map<Long, Reset> resets = new HashMap<>();
    private final Map<String, Long> requestIps = new HashMap<>();
    private final Map<Long, Long> requestAccounts = new HashMap<>();
    private final Map<Long, Long> resetAccounts = new HashMap<>();

    DiscordAccountRequests(Server server) {
        this.server = server;
    }

    static boolean validDiscordName(String name) {
        return name.matches("[a-z0-9_.]{2,32}") && !name.contains("..");
    }

    synchronized String issuePairing(int playerId, String discordName, long now) {
        pairings.values().removeIf(entry -> entry.expiresAt <= now || entry.playerId == playerId);
        if (pairings.size() >= MAX_PENDING) return "";
        String token;
        do {
            token = secret(16);
        } while (pairings.containsKey(token));
        pairings.put(token, new Pairing(playerId, discordName, now + EXPIRY));
        return token;
    }

    synchronized int claimPairing(String token, long discordId, String discordName, long now) throws SQLException {
        Pairing pairing = pairings.get(token);
        if (pairing == null || pairing.expiresAt <= now
            || !pairing.discordName.isEmpty() && !pairing.discordName.equals(discordName)) return 0;

        // The link is a conditional insert. A pending request cannot replace a link
        // on either the character or the Discord ID. Codes are consumed only on success.
        String cache = table("player_cache");
        try (Connection connection = open();
             PreparedStatement link = connection.prepareStatement(
                 "INSERT INTO " + cache + " (playerID,type,`key`,value) SELECT ?,3,'discordID',? "
                     + "WHERE NOT EXISTS (SELECT 1 FROM " + cache + " WHERE `key`='discordID' AND (playerID=? OR value=?))")) {
            String id = Long.toUnsignedString(discordId);
            link.setInt(1, pairing.playerId);
            link.setString(2, id);
            link.setInt(3, pairing.playerId);
            link.setString(4, id);
            if (link.executeUpdate() != 1) return 0;
        }
        pairings.remove(token);
        return pairing.playerId;
    }

    synchronized boolean acceptRequestFrom(String address, long now) {
        return remember(requestIps, address, now, IP_COOLDOWN);
    }

    synchronized String issueReset(long discordId, int playerId, long now) {
        resets.values().removeIf(row -> row.expiresAt <= now);
        if (resets.size() >= MAX_PENDING || !remember(requestAccounts, discordId, now, ACCOUNT_COOLDOWN)) return "";
        String token = secret(16);
        resets.put(discordId, new Reset(playerId, token, now + EXPIRY));
        return token;
    }

    synchronized int claimReset(long discordId, String token, long now) {
        Reset reset = resets.get(discordId);
        if (reset == null || reset.expiresAt <= now || !reset.token.equals(token)
            || !remember(resetAccounts, discordId, now, RESET_COOLDOWN)) return 0;
        resets.remove(discordId);
        return reset.playerId;
    }

    synchronized void allowResetRetry(long discordId) {
        resetAccounts.remove(discordId);
        requestAccounts.remove(discordId);
    }

    long linkedDiscordId(int playerId) throws SQLException {
        try (Connection connection = open();
             PreparedStatement lookup = connection.prepareStatement(
                 "SELECT value FROM " + table("player_cache") + " WHERE `key`='discordID' AND playerID=?")) {
            lookup.setInt(1, playerId);
            try (ResultSet rows = lookup.executeQuery()) {
                if (!rows.next()) return 0L;
                long id = rows.getLong(1);
                return rows.next() ? 0L : id;
            }
        }
    }

    int linkedPlayerId(long discordId) throws SQLException {
        try (Connection connection = open();
             PreparedStatement lookup = connection.prepareStatement(
                 "SELECT playerID FROM " + table("player_cache") + " WHERE `key`='discordID' AND value=?")) {
            lookup.setString(1, Long.toUnsignedString(discordId));
            try (ResultSet rows = lookup.executeQuery()) {
                if (!rows.next()) return 0;
                int id = rows.getInt(1);
                return rows.next() ? 0 : id;
            }
        }
    }

    boolean replacePassword(long discordId, PlayerLoginData account, String temporary, long expiresAt) throws SQLException {
        String sql = "UPDATE " + table("players") + " SET pass=? WHERE id=? AND pass=? "
            + "AND EXISTS (SELECT 1 FROM " + table("player_cache") + " WHERE playerID=? AND `key`='discordID' AND value=?)";
        try (Connection connection = open(); PreparedStatement reset = connection.prepareStatement(sql)) {
            reset.setString(1, DataConversions.hashTemporaryPassword(temporary, account.salt, expiresAt));
            reset.setInt(2, account.id);
            reset.setString(3, account.password);
            reset.setInt(4, account.id);
            reset.setString(5, Long.toUnsignedString(discordId));
            return reset.executeUpdate() == 1;
        }
    }

    private Connection open() throws SQLException {
        return ((JDBCDatabase) server.getDatabase()).getConnection().openIsolatedConnection();
    }

    private String table(String name) {
        return "`" + server.getConfig().DB_TABLE_PREFIX + name + "`";
    }

    static String secret(int length) {
        StringBuilder result = new StringBuilder(length);
        for (int i = 0; i < length; i++) result.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        return result.toString();
    }

    private static <K> boolean remember(Map<K, Long> entries, K key, long now, long duration) {
        if (entries.getOrDefault(key, 0L) > now) return false;
        entries.values().removeIf(end -> end <= now);
        if (entries.size() >= MAX_PENDING) return false;
        entries.put(key, now + duration);
        return true;
    }

    private static final class Pairing {
        final int playerId;
        final String discordName;
        final long expiresAt;

        Pairing(int playerId, String discordName, long expiresAt) {
            this.playerId = playerId;
            this.discordName = discordName;
            this.expiresAt = expiresAt;
        }
    }

    private static final class Reset {
        final int playerId;
        final String token;
        final long expiresAt;

        Reset(int playerId, String token, long expiresAt) {
            this.playerId = playerId;
            this.token = token;
            this.expiresAt = expiresAt;
        }
    }
}
