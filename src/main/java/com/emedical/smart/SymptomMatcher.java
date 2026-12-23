package com.emedical.smart;

import com.emedical.user.DepartmentController.DepartmentDto;
import java.util.List;

/** Strategy pattern: a machine learning matcher can replace the rules without changing other code. */
public interface SymptomMatcher {

    /** Departments only. It never names a disease. */
    record Suggestion(boolean emergency, boolean matched, List<DepartmentDto> departments) {
    }

    Suggestion suggest(String text);
}
