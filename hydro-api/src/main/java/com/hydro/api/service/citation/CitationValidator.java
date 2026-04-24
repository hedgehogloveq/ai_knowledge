package com.hydro.api.service.citation;

import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class CitationValidator {

    private static final Pattern CITATION_PATTERN = Pattern.compile("\\[(\\d+)]");

    public ValidationResult validate(String answer, int maxIndex, boolean requireAtLeastOneCitation) {
        if (answer == null || answer.isBlank()) {
            return ValidationResult.invalid("回答为空");
        }

        Set<Integer> citedIndexes = new LinkedHashSet<>();
        Matcher matcher = CITATION_PATTERN.matcher(answer);
        while (matcher.find()) {
            citedIndexes.add(Integer.parseInt(matcher.group(1)));
        }

        // 严格模式下，要求模型必须显式引用至少一个证据编号。
        if (requireAtLeastOneCitation && citedIndexes.isEmpty()) {
            return ValidationResult.invalid("未检测到引用编号");
        }

        for (Integer index : citedIndexes) {
            if (index < 1 || index > maxIndex) {
                return ValidationResult.invalid("存在越界引用编号: [" + index + "]");
            }
        }

        return ValidationResult.valid(citedIndexes);
    }

    public record ValidationResult(boolean valid, String reason, Set<Integer> citedIndexes) {
        public static ValidationResult valid(Set<Integer> citedIndexes) {
            return new ValidationResult(true, "", citedIndexes);
        }

        public static ValidationResult invalid(String reason) {
            return new ValidationResult(false, reason, Set.of());
        }
    }
}
