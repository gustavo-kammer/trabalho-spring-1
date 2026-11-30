package com.example.ricceta_mia.service.feed;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

public final class IngredientExtractor {

    private static final int MAX_WORDS = 3;

    private static final Pattern SPLIT = Pattern.compile("[\\n\\r;,]+|\\s+e\\s+");
    private static final Pattern PARENTHESES = Pattern.compile("\\([^)]*\\)");
    private static final Pattern SPOON = Pattern.compile("\\bcolher(es)?\\s+(de\\s+)?(sopa|cha|cafe|sobremesa)\\b");
    private static final Pattern NON_LETTERS = Pattern.compile("[^a-z\\s-]");
    private static final Pattern DESCRIPTOR = Pattern.compile(
            "(picad|ralad|fresc|cozid|moid|fatiad|cortad|triturad|derretid|amassad|descascad|temperad|madur|lavad"
                    + "|batid|desfiad|refogad|peneirad|gelad|picadinh|aproximad)\\w*");

    private static final Set<String> UNITS = Set.of(
            "g", "kg", "mg", "ml", "l", "gr", "grama", "gramas", "quilo", "quilos", "litro", "litros",
            "xicara", "xicaras", "xic", "colher", "colheres", "copo", "copos", "lata", "latas", "pacote", "pacotes",
            "unidade", "unidades", "un", "dente", "dentes", "pitada", "pitadas", "fatia", "fatias", "maco", "macos",
            "ramo", "ramos", "folha", "folhas", "pedaco", "pedacos", "tablete", "tabletes", "caixa", "caixinha",
            "pote", "potes", "sache", "envelope", "gota", "gotas", "punhado", "fio", "cubos", "rodelas", "tiras");

    private static final Set<String> STOPWORDS = Set.of(
            "de", "do", "da", "dos", "das", "a", "o", "as", "os", "um", "uma", "uns", "umas", "meia", "meio", "com",
            "sem", "para", "em", "gosto", "qb", "cerca", "grande", "grandes", "pequeno", "pequena", "pequenos",
            "pequenas", "medio", "media", "medios", "medias", "bem", "opcional");

    private static final Set<String> BASICS = Set.of(
            "sal", "agua", "oleo", "acucar", "pimenta", "pimenta-do-reino", "azeite");

    private IngredientExtractor() {
    }

    public static List<String> extract(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        Set<String> names = new LinkedHashSet<>();
        for (String item : SPLIT.split(normalize(text))) {
            String name = clean(item);
            if (!name.isEmpty() && !BASICS.contains(name) && !BASICS.contains(keyOf(name))) {
                names.add(name);
            }
        }
        return List.copyOf(names);
    }

    public static List<String> extractKeys(String text) {
        Set<String> keys = new LinkedHashSet<>();
        for (String name : extract(text)) {
            keys.add(keyOf(name));
        }
        return List.copyOf(keys);
    }

    public static String keyOf(String name) {
        String first = name.split(" ")[0];
        return singular(first);
    }

    private static String clean(String item) {
        String text = SPOON.matcher(PARENTHESES.matcher(item).replaceAll(" ")).replaceAll(" ");
        text = NON_LETTERS.matcher(text).replaceAll(" ");
        List<String> words = new ArrayList<>();
        for (String word : text.trim().split("\\s+")) {
            if (word.isEmpty() || word.equals("-") || DESCRIPTOR.matcher(word).matches()) {
                continue;
            }
            if (words.isEmpty() && (UNITS.contains(word) || STOPWORDS.contains(word))) {
                continue;
            }
            if (!words.isEmpty() && STOPWORDS.contains(word) && !word.equals("de") && !word.equals("do")
                    && !word.equals("da")) {
                continue;
            }
            words.add(word);
        }
        while (!words.isEmpty() && STOPWORDS.contains(words.getLast())) {
            words.removeLast();
        }
        if (words.size() > MAX_WORDS) {
            words = words.subList(0, MAX_WORDS);
            while (!words.isEmpty() && STOPWORDS.contains(words.getLast())) {
                words = words.subList(0, words.size() - 1);
            }
        }
        String name = String.join(" ", words);
        return name.length() < 2 ? "" : name;
    }

    private static String singular(String word) {
        if (word.endsWith("oes") || word.endsWith("aes")) {
            return word.substring(0, word.length() - 3) + "ao";
        }
        if (word.endsWith("s") && word.length() > 3) {
            return word.substring(0, word.length() - 1);
        }
        return word;
    }

    private static String normalize(String text) {
        String withoutAccents = Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return withoutAccents.toLowerCase(Locale.ROOT);
    }
}
