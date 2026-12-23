package com.emedical.smart;

import com.emedical.user.DepartmentController.DepartmentDto;
import com.emedical.user.DepartmentEntity;
import com.emedical.user.DepartmentRepository;
import java.text.Normalizer;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class RuleBasedMatcher implements SymptomMatcher {

    private final SymptomRuleRepository rules;
    private final DepartmentRepository departments;

    public RuleBasedMatcher(SymptomRuleRepository rules, DepartmentRepository departments) {
        this.rules = rules;
        this.departments = departments;
    }

    /** What the rules found: is it an emergency, did any rule match, and the points of each department. */
    record Found(boolean emergency, boolean any, Map<DepartmentDto, Integer> points) {
    }

    @Override
    @Transactional(readOnly = true)
    public Suggestion suggest(String input) {
        Found found = find(input);
        // 4. keep the best three
        List<DepartmentDto> best = found.points().entrySet().stream()
                .sorted(Map.Entry.<DepartmentDto, Integer>comparingByValue(Comparator.reverseOrder()))
                .limit(3)
                .map(Map.Entry::getKey)
                .toList();
        // 5. nothing matched: General Medicine
        return new Suggestion(found.emergency(), found.any(), best.isEmpty() ? startHere() : best);
    }

    Found find(String input) {
        // 1. small letters, no punctuation
        String text = " " + normal(input) + " ";
        List<SymptomRuleEntity> found = rules.findAllWithDepartment().stream()
                .filter(rule -> containsWord(text, normal(rule.getKeyword())))
                .toList();
        // 2. an emergency always comes first
        boolean emergency = found.stream().anyMatch(SymptomRuleEntity::isEmergency);
        // 3. add points for each department
        Map<DepartmentDto, Integer> points = new LinkedHashMap<>();
        for (SymptomRuleEntity rule : found) {
            if (!rule.isEmergency() && rule.getDepartment() != null) {
                points.merge(dto(rule.getDepartment()), rule.getWeight(), Integer::sum);
            }
        }
        return new Found(emergency, !found.isEmpty(), points);
    }

    /** General Medicine, the place to start when nothing matched. */
    List<DepartmentDto> startHere() {
        List<DepartmentEntity> all = departments.findAll(Sort.by("id"));
        return all.stream().filter(department -> department.getName().equals("General Medicine")).findFirst()
                .or(() -> all.stream().findFirst())
                .map(department -> List.of(dto(department)))
                .orElse(List.of());
    }

    /** Letters (\p{L}), Hindi vowel signs (\p{M}) and numbers stay. Everything else becomes one space. */
    static String normal(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFC).toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{M}\\p{N}]+", " ").trim();
    }

    /** Whole words only, so "ear" is not found inside "heart". Simple plurals also match. */
    private static boolean containsWord(String text, String word) {
        return text.contains(" " + word + " ") || text.contains(" " + word + "s ")
                || text.contains(" " + word + "es ");
    }

    static DepartmentDto dto(DepartmentEntity department) {
        return new DepartmentDto(department.getId(), department.getName());
    }
}
