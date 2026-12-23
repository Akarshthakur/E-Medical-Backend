package com.emedical.smart;

import com.emedical.common.ApiException;
import com.emedical.common.Checks;
import com.emedical.smart.SymptomMatcher.Suggestion;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SymptomController {

    public record SymptomRequest(String text) {
    }

    private final SymptomMatcher matcher;

    public SymptomController(SymptomMatcher matcher) {
        this.matcher = matcher;
    }

    @PostMapping("/api/v1/symptoms/check")
    @PreAuthorize("hasRole('PATIENT')")
    public Suggestion check(@RequestBody SymptomRequest request) {
        String text = Checks.text(request.text(), 500, "Write how you feel first.");
        if (RuleBasedMatcher.normal(text).length() < 2) {
            throw ApiException.badRequest("Write how you feel first.");
        }
        return matcher.suggest(text);
    }
}
