package me.better.darkcore.chats;

import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.List;
import java.util.regex.Pattern;

public class WordFilter {
   private final List<Pattern> patterns;

   public WordFilter(List<String> blockedWords) {
      this.patterns = blockedWords.stream().map(word -> Pattern.compile("(?<![a-z0-9])" + Pattern.quote(normalize(word)) + "(?![a-z0-9])")).toList();
   }

   public boolean isBlocked(String message) {
      String normalized = normalize(message);

      for (Pattern pattern : this.patterns) {
         if (pattern.matcher(normalized).find()) {
            return true;
         }
      }

      return false;
   }

   private static String normalize(String input) {
      String stripped = Normalizer.normalize(input, Form.NFD).replaceAll("\\p{M}", "").replaceAll("[\\u200B-\\u200F\\uFEFF]", "");
      return stripped.toLowerCase();
   }
}
