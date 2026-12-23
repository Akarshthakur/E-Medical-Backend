package com.emedical.smart;

import com.emedical.smart.SymptomModel.Guess;
import com.emedical.user.DepartmentController.DepartmentDto;
import com.emedical.user.DepartmentRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ranks departments with the machine learning model and the word rules together (FR-18).
 * Emergencies come only from the fixed words: the model can never hide a warning.
 * Set SYMPTOM_MATCHER=rules to use the rules alone.
 */
@Component
@Primary
@ConditionalOnProperty(name = "emedical.symptoms.matcher", havingValue = "ml", matchIfMissing = true)
public class MlMatcher implements SymptomMatcher {

    private static final Logger LOG = LoggerFactory.getLogger(MlMatcher.class);
    /** How much a rule adds to the chance from the model. */
    private static final double RULE_SHARE = 0.5;
    /** Below this the model is only guessing, so we say that nothing matched. */
    private static final double SURE = 0.3;
    /** A second or third department needs at least this. */
    private static final double WORTH_SHOWING = 0.1;

    private final RuleBasedMatcher rules;
    private final DepartmentRepository departments;
    private final SymptomModel model;

    public MlMatcher(RuleBasedMatcher rules, DepartmentRepository departments) {
        this.rules = rules;
        this.departments = departments;
        long start = System.nanoTime();
        try {
            var examples = SymptomModel.readExamples(
                    new ClassPathResource("symptoms/examples.txt").getContentAsString(StandardCharsets.UTF_8));
            this.model = new SymptomModel(examples);
            LOG.info("Symptom model learned from {} examples in {} ms", examples.size(),
                    (System.nanoTime() - start) / 1_000_000);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Suggestion suggest(String text) {
        RuleBasedMatcher.Found found = rules.find(text);
        Map<String, Double> scores = new HashMap<>();
        for (Guess guess : model.guess(text)) {
            scores.put(guess.label(), guess.chance());
        }
        double allPoints = found.points().values().stream().mapToInt(Integer::intValue).sum();
        found.points().forEach((department, points) ->
                scores.merge(department.name(), RULE_SHARE * points / allPoints, Double::sum));

        Map.Entry<String, Double> top = scores.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow();
        if (top.getKey().equals(SymptomModel.NOT_A_SYMPTOM) || top.getValue() < SURE) {
            return new Suggestion(found.emergency(), found.emergency(), rules.startHere());
        }
        Map<String, DepartmentDto> byName = departments.findAll().stream().map(RuleBasedMatcher::dto)
                .collect(Collectors.toMap(DepartmentDto::name, Function.identity()));
        List<DepartmentDto> best = scores.entrySet().stream()
                .filter(entry -> entry.getValue() >= WORTH_SHOWING && byName.containsKey(entry.getKey()))
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(3)
                .map(entry -> byName.get(entry.getKey()))
                .toList();
        return best.isEmpty() ? new Suggestion(found.emergency(), found.emergency(), rules.startHere())
                : new Suggestion(found.emergency(), true, best);
    }
}
