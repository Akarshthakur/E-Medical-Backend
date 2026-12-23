package com.emedical;

import com.emedical.smart.MlMatcher;
import com.emedical.smart.RuleBasedMatcher;
import com.emedical.smart.SymptomMatcher;
import com.emedical.smart.SymptomMatcher.Suggestion;
import com.emedical.smart.SymptomModel;
import com.emedical.smart.SymptomModel.Example;
import com.emedical.smart.SymptomRuleRepository;
import com.emedical.user.DepartmentRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class SymptomModelTest extends IntegrationTest {

    @Autowired
    private SymptomMatcher matcher;
    @Autowired
    private RuleBasedMatcher rules;
    @Autowired
    private DepartmentRepository departments;
    @Autowired
    private JdbcTemplate sql;

    private static List<Example> read(String file) throws IOException {
        return SymptomModel.readExamples(
                new ClassPathResource("symptoms/" + file).getContentAsString(StandardCharsets.UTF_8));
    }

    /** The test list was never used for learning, so this shows how the checker does with new sentences. */
    @Test
    void theModelBeatsTheRulesOnSentencesItNeverSaw() throws Exception {
        List<Example> all = read("test-list.txt");
        List<Example> symptoms = all.stream()
                .filter(example -> !example.label().equals(SymptomModel.NOT_A_SYMPTOM)).toList();
        double modelFirst = share(symptoms, matcher, true);
        double modelInList = share(symptoms, matcher, false);
        double rulesFirst = share(symptoms, rules, true);
        long nonsense = all.stream().filter(example -> example.label().equals(SymptomModel.NOT_A_SYMPTOM))
                .filter(example -> matcher.suggest(example.text()).matched()).count();
        System.out.printf(Locale.ROOT, "SYMPTOMS %d sentences: model first %.1f%%, in list %.1f%%, rules first %.1f%%, "
                + "other text matched %d of %d%n", symptoms.size(), modelFirst, modelInList, rulesFirst, nonsense,
                all.size() - symptoms.size());
        assertTrue(modelFirst >= 78, "first suggestion right: " + modelFirst);
        assertTrue(modelInList >= 88, "right one in the list: " + modelInList);
        assertTrue(modelFirst >= rulesFirst + 25, "rules: " + rulesFirst);
        assertTrue(nonsense <= 2, "other text matched: " + nonsense);
    }

    private static double share(List<Example> examples, SymptomMatcher matcher, boolean firstOnly) {
        long right = examples.stream().filter(example -> matcher.suggest(example.text()).departments().stream()
                .limit(firstOnly ? 1 : 3).anyMatch(row -> row.name().equals(example.label()))).count();
        return 100.0 * right / examples.size();
    }

    @Test
    void theModelNeverHidesAnEmergency() throws Exception {
        List<String> words = sql.queryForList("SELECT keyword FROM symptom_rules WHERE emergency", String.class);
        assertTrue(words.size() > 25);
        for (String word : words) {
            for (String text : List.of(word, "hello " + word + " and my skin is itchy", "मुझे " + word + " है")) {
                Suggestion result = matcher.suggest(text);
                assertTrue(result.emergency() && result.matched(), text);
                assertFalse(result.departments().isEmpty(), text);
            }
        }
        for (String chest : List.of("chest pain", "chest pain since last night", "I have chest pain",
                "kal se seene mein dard", "सीने में दर्द", "मुझे छाती में दर्द है")) {
            assertEquals("Heart (Cardiology)", matcher.suggest(chest).departments().getFirst().name(), chest);
        }
        for (Example example : read("test-list.txt")) {
            assertEquals(rules.suggest(example.text()).emergency(), matcher.suggest(example.text()).emergency());
        }
    }

    @Test
    void theExamplesAreInOrder() throws Exception {
        Set<String> names = departments.findAll().stream().map(row -> row.getName()).collect(Collectors.toSet());
        names.add(SymptomModel.NOT_A_SYMPTOM);
        Set<String> learned = new HashSet<>();
        for (Example example : read("examples.txt")) {
            assertTrue(names.contains(example.label()), "no department called " + example.label());
            assertTrue(learned.add(example.text().toLowerCase(Locale.ROOT)), "twice: " + example.text());
        }
        for (Example example : read("test-list.txt")) {
            assertFalse(learned.contains(example.text().toLowerCase(Locale.ROOT)), "also learned: " + example.text());
        }
    }

    @Test
    void aNewDepartmentWorksWithARuleAlone() {
        sql.update("INSERT INTO departments (name) VALUES ('Sleep clinic')");
        sql.update("INSERT INTO symptom_rules (keyword, department_id, weight) "
                + "SELECT 'sleepwalking', id, 5 FROM departments WHERE name = 'Sleep clinic'");
        assertTrue(matcher.suggest("sleepwalking").departments().stream()
                .anyMatch(row -> row.name().equals("Sleep clinic")));
    }

    @Test
    void aSettingSwitchesBackToTheRules() {
        assertInstanceOf(MlMatcher.class, matcher);
        new ApplicationContextRunner()
                .withBean(SymptomRuleRepository.class, () -> mock(SymptomRuleRepository.class))
                .withBean(DepartmentRepository.class, () -> mock(DepartmentRepository.class))
                .withUserConfiguration(RuleBasedMatcher.class, MlMatcher.class)
                .withPropertyValues("emedical.symptoms.matcher=rules")
                .run(context -> assertInstanceOf(RuleBasedMatcher.class, context.getBean(SymptomMatcher.class)));
    }
}
