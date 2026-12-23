package com.emedical.smart;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * The machine learning part of the symptom checker, called logistic regression.
 * It learns one weight for every piece of text and every department from example sentences.
 * The website's demo mode has the same model in src/lib/demo/symptomModel.js.
 */
public final class SymptomModel {

    public static final String NOT_A_SYMPTOM = "Not a symptom";

    public record Example(String label, String text) {
    }

    /** Chance is between 0 and 1. The chances of all labels add up to 1. */
    public record Guess(String label, double chance) {
    }

    private record Row(Collection<String> found, int answer) {
    }

    private static final int ROUNDS = 60;
    private static final double STEP = 2;
    /** Keeps weights small, so one rare word cannot decide alone. */
    private static final double SHRINK = 0.0005;

    private final List<String> labels;
    private final Map<String, double[]> weights = new HashMap<>();

    public SymptomModel(List<Example> examples) {
        labels = examples.stream().map(Example::label).distinct().toList();
        List<Row> rows = examples.stream()
                .map(example -> new Row(features(example.text()), labels.indexOf(example.label()))).toList();
        rows.forEach(row -> row.found().forEach(piece -> weights.put(piece, new double[labels.size()])));

        // Guess, compare with the answer, move the weights a little.
        // The order is fixed, so the result is always the same.
        for (int round = 0; round < ROUNDS; round++) {
            double step = STEP / (1 + round * 0.05);
            for (int i = 0; i < rows.size(); i++) {
                Row row = rows.get((i * 97) % rows.size()); // mixes the departments
                double[] chances = chances(row.found());
                double size = size(row.found());
                for (String piece : row.found()) {
                    double[] weight = weights.get(piece);
                    for (int k = 0; k < weight.length; k++) {
                        double mistake = chances[k] - (k == row.answer() ? 1 : 0);
                        weight[k] -= step * (mistake * size + SHRINK * weight[k]);
                    }
                }
            }
        }
    }

    /** "[Department]" starts a part, every line below it is one example, # starts a note. */
    public static List<Example> readExamples(String file) {
        List<Example> examples = new ArrayList<>();
        String label = null;
        for (String line : file.lines().map(String::trim).toList()) {
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.startsWith("[")) {
                label = line.substring(1, line.length() - 1);
            } else {
                examples.add(new Example(label, line));
            }
        }
        return examples;
    }

    /** All labels, the most likely one first. */
    public List<Guess> guess(String text) {
        double[] chances = chances(features(text));
        return IntStream.range(0, chances.length).mapToObj(k -> new Guess(labels.get(k), chances[k]))
                .sorted(Comparator.comparingDouble(Guess::chance).reversed()).toList();
    }

    private double[] chances(Collection<String> found) {
        double[] scores = new double[labels.size()];
        double size = size(found);
        for (String piece : found) {
            double[] weight = weights.get(piece);
            for (int k = 0; weight != null && k < scores.length; k++) {
                scores[k] += weight[k] * size;
            }
        }
        double top = Arrays.stream(scores).max().orElse(0);
        double[] powers = Arrays.stream(scores).map(score -> Math.exp(score - top)).toArray();
        double total = Arrays.stream(powers).sum();
        return Arrays.stream(powers).map(power -> power / total).toArray();
    }

    /** Makes long and short texts count the same. */
    private static double size(Collection<String> found) {
        return 1 / Math.sqrt(Math.max(1, found.size()));
    }

    /**
     * Whole words, pairs of words, and pieces of 3 and 4 letters. The pieces help with spelling
     * mistakes and Hinglish: "bukhar" and "bukhaar" share most of them.
     */
    private static Collection<String> features(String text) {
        LinkedHashSet<String> found = new LinkedHashSet<>();
        String before = null;
        for (String word : RuleBasedMatcher.normal(text).split(" ")) {
            if (word.isEmpty()) {
                continue;
            }
            found.add("w:" + word);
            if (before != null) {
                found.add("p:" + before + " " + word);
            }
            before = word;
            String letters = " " + word + " ";
            for (int size = 3; size <= 4; size++) {
                for (int start = 0; start + size <= letters.length(); start++) {
                    found.add("c:" + letters.substring(start, start + size));
                }
            }
        }
        return found;
    }
}
