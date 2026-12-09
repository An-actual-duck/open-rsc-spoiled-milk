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
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

final class DiscordAccountRequests {
    static final int PAIRING_CODE_LENGTH = 4;
    private static final int MAX_PENDING = 4096;
    private static final int MAX_PAIRING_ATTEMPTS = 5;
    private static final long EXPIRY = TimeUnit.MINUTES.toMillis(10);
    private static final long IP_COOLDOWN = TimeUnit.SECONDS.toMillis(20);
    private static final long ACCOUNT_COOLDOWN = TimeUnit.MINUTES.toMillis(2);
    private static final long RESET_COOLDOWN = TimeUnit.MINUTES.toMillis(10);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789";

    private final Server server;
    private final Map<String, Pairing> pairings = new HashMap<>();
    private final Map<Long, PairingAttempts> pairingAttempts = new HashMap<>();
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
        if (!validDiscordName(discordName)) return "";
        pairings.values().removeIf(entry -> entry.expiresAt <= now || entry.playerId == playerId);
        if (pairings.size() >= MAX_PENDING) return "";
        String token;
        do {
            token = secret(PAIRING_CODE_LENGTH).toUpperCase(Locale.ROOT);
        } while (pairings.containsKey(token));
        pairings.put(token, new Pairing(token, playerId, discordName, now + EXPIRY));
        return token;
    }

    synchronized Pairing beginPairing(String token, long discordId, String discordName, long now) {
        if (token.length() != PAIRING_CODE_LENGTH || !acceptPairingAttempt(discordId, now)) return null;
        Pairing pairing = pairings.get(token.toUpperCase(Locale.ROOT));
        if (pairing == null || pairing.expiresAt <= now || pairing.verifyingDiscordId != 0
            || !pairing.discordName.equals(discordName.toLowerCase(Locale.ROOT))) return null;
        pairing.verifyingDiscordId = discordId;
        return pairing;
    }

    synchronized void cancelPairing(Pairing pairing) {
        pairing.verifyingDiscordId = 0;
    }

    synchronized int claimPairing(Pairing pairing, long now) throws SQLException {
        long discordId = pairing.verifyingDiscordId;
        if (discordId == 0 || pairing.expiresAt <= now || pairings.get(pairing.code) != pairing) return 0;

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
            pairings.remove(pairing.code);
            return pairing.playerId;
        } finally {
            cancelPairing(pairing);
        }
    }

    private boolean acceptPairingAttempt(long discordId, long now) {
        PairingAttempts attempts = pairingAttempts.get(discordId);
        if (attempts == null || attempts.expiresAt <= now) {
            pairingAttempts.values().removeIf(entry -> entry.expiresAt <= now);
            if (pairingAttempts.size() >= MAX_PENDING) return false;
            attempts = new PairingAttempts(now + EXPIRY);
            pairingAttempts.put(discordId, attempts);
        }
        if (attempts.count >= MAX_PAIRING_ATTEMPTS) return false;
        attempts.count++;
        return true;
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

    static final class Pairing {
        final String code;
        final int playerId;
        final String discordName;
        final long expiresAt;
        long verifyingDiscordId;

        Pairing(String code, int playerId, String discordName, long expiresAt) {
            this.code = code;
            this.playerId = playerId;
            this.discordName = discordName;
            this.expiresAt = expiresAt;
        }
    }

    private static final class PairingAttempts {
        final long expiresAt;
        int count;

        PairingAttempts(long expiresAt) {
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
