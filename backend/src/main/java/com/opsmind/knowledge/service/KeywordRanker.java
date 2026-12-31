package com.opsmind.knowledge.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 关键词排序：按问句词项在标题、章节和正文中的覆盖程度打分。
 */
public final class KeywordRanker {

    private KeywordRanker() {
    }

    public static List<String> tokenize(String query) {
        List<String> tokens = new ArrayList<>();
        if (query == null || query.isBlank()) {
            return tokens;
        }
        String cleaned = query.toLowerCase(Locale.ROOT).replaceAll("[\\p{Punct}\\s]+", " ").trim();
        StringBuilder ascii = new StringBuilder();
        StringBuilder hans = new StringBuilder();
        for (char c : cleaned.toCharArray()) {
            if (c < 128) {
                flushHans(tokens, hans);
                if (c == ' ') {
                    flushAscii(tokens, ascii);
                } else {
                    ascii.append(c);
                }
            } else {
                flushAscii(tokens, ascii);
                hans.append(c);
            }
        }
        flushAscii(tokens, ascii);
        flushHans(tokens, hans);
        return tokens.stream().filter(token -> token.length() >= 2).distinct().toList();
    }

    public static int score(String haystack, List<String> tokens) {
        if (haystack == null || tokens == null || tokens.isEmpty()) {
            return 0;
        }
        String text = haystack.toLowerCase(Locale.ROOT);
        int score = 0;
        for (String token : tokens) {
            if (text.contains(token)) {
                score += token.length();
            }
        }
        return score;
    }

    public static List<Long> rank(Map<Long, Integer> scores, int limit) {
        List<Map.Entry<Long, Integer>> ordered = new ArrayList<>(scores.entrySet());
        ordered.sort(Comparator.<Map.Entry<Long, Integer>>comparingInt(Map.Entry::getValue).reversed()
                .thenComparing(Map.Entry::getKey));
        int size = Math.min(Math.max(limit, 0), ordered.size());
        return ordered.subList(0, size).stream()
                .filter(entry -> entry.getValue() > 0)
                .map(Map.Entry::getKey)
                .toList();
    }

    public static Map<Long, Integer> newScoreMap() {
        return new LinkedHashMap<>();
    }

    private static void flushAscii(List<String> tokens, StringBuilder ascii) {
        if (ascii.length() > 0) {
            tokens.add(ascii.toString());
            ascii.setLength(0);
        }
    }

    private static void flushHans(List<String> tokens, StringBuilder hans) {
        if (hans.length() == 0) {
            return;
        }
        String text = hans.toString();
        tokens.add(text);
        for (int i = 0; i + 1 < text.length(); i++) {
            tokens.add(text.substring(i, i + 2));
        }
        hans.setLength(0);
    }
}
