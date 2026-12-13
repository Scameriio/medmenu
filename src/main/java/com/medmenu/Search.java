package ru.medmenu;

import java.util.Locale;

/** Поиск по ключевым словам: без учёта регистра и ё/е, все слова запроса обязательны, окончания игнорируются. */
public final class Search {
    private Search() {}

    public static String norm(String s) {
        if (s == null) return "";
        s = s.toLowerCase(Locale.ROOT).replace('ё', 'е');
        StringBuilder sb = new StringBuilder(s.length());
        boolean space = true;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                sb.append(c);
                space = false;
            } else if (!space) {
                sb.append(' ');
                space = true;
            }
        }
        return sb.toString().trim();
    }

    public static String[] words(String s) {
        String n = norm(s);
        return n.isEmpty() ? new String[0] : n.split(" ");
    }

    public static String[] tokens(String query) {
        return words(query);
    }

    /** Грубое отсечение окончания: «носилки» -> «носил», чтобы находить «носилках», «носилок». */
    private static String stem(String t) {
        int n = t.length();
        if (n >= 6) return t.substring(0, n - 2);
        if (n >= 4) return t.substring(0, n - 1);
        return null;
    }

    private static int wordScore(String[] words, String tok, String stem) {
        int best = 0;
        for (String w : words) {
            if (w.equals(tok)) return 100;
            if (w.startsWith(tok)) best = Math.max(best, 80);
            else if (stem != null && w.startsWith(stem)) best = Math.max(best, 55);
            else if (tok.length() >= 3 && w.contains(tok)) best = Math.max(best, 25);
        }
        return best;
    }

    /** 0 — не подходит. Иначе чем больше, тем лучше. */
    public static int score(Entry e, String[] tokens) {
        if (tokens.length == 0) return 0;
        int total = 0;
        for (String t : tokens) {
            String st = stem(t);
            int s = wordScore(e.kwWords(), t, st) * 12 / 10;
            s = Math.max(s, wordScore(e.nameWords(), t, st));
            s = Math.max(s, wordScore(e.catWords(), t, st) / 2);
            s = Math.max(s, wordScore(e.textWords(), t, st) * 6 / 10);
            if (s == 0) return 0;
            total += s;
        }
        return total;
    }
}
