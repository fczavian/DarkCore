package me.better.darkcore.leaderboard;

import java.util.UUID;

public record LeaderboardTopEntry(int rank, UUID uuid, String name, double value) {
}
