package me.better.darkcore.chatgames;

import java.util.Set;

record ChatGamesModule$Game(String type, String question, String shownAnswer, Set<String> answers, long startedAt, long endsAt) {
}
