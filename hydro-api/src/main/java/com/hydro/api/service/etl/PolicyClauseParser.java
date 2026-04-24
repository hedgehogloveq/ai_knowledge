package com.hydro.api.service.etl;

import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class PolicyClauseParser {

    private static final Pattern PREFACE_LINE_PATTERN = Pattern.compile("(?m)^\\s*(前\\s*言|引\\s*言|绪\\s*论|总\\s*则)\\s*$");
    private static final Pattern CHAPTER_LINE_PATTERN = Pattern.compile("(?m)^\\s*(第\\s*[一二三四五六七八九十百千零〇0-9]+\\s*章)\\b");
    private static final Pattern SECTION_LINE_PATTERN = Pattern.compile("(?m)^\\s*(第\\s*[一二三四五六七八九十百千零〇0-9]+\\s*节)\\b");
    private static final Pattern ARTICLE_LINE_PATTERN = Pattern.compile("(?m)^\\s*(第\\s*[一二三四五六七八九十百千零〇0-9]+\\s*条)\\b");
    private static final Pattern ZH_LEVEL1_LINE_PATTERN = Pattern.compile("(?m)^\\s*([一二三四五六七八九十百千零〇]{1,4})\\s*[、.．]");
    private static final Pattern ZH_LEVEL2_LINE_PATTERN = Pattern.compile("(?m)^\\s*[（(]\\s*([一二三四五六七八九十百千零〇]{1,4})\\s*[）)]");
    private static final Pattern ARABIC_LEVEL_LINE_PATTERN = Pattern.compile("(?m)^\\s*(\\d{1,3})\\s*[、.．)]");
    private static final Pattern CLAUSE_DECIMAL_PATTERN = Pattern.compile("(?<!\\d)(\\d{1,3}(?:\\.\\d{1,3}){1,4})(?!\\d)");

    private static final Pattern PREFACE_INLINE_PATTERN = Pattern.compile("(前\\s*言|引\\s*言|绪\\s*论|总\\s*则)");
    private static final Pattern CHAPTER_INLINE_PATTERN = Pattern.compile("(第\\s*[一二三四五六七八九十百千零〇0-9]+\\s*章)");
    private static final Pattern SECTION_INLINE_PATTERN = Pattern.compile("(第\\s*[一二三四五六七八九十百千零〇0-9]+\\s*节)");
    private static final Pattern ARTICLE_INLINE_PATTERN = Pattern.compile("(第\\s*[一二三四五六七八九十百千零〇0-9]+\\s*条)");

    private static final Pattern PAGE_ZH_PATTERN = Pattern.compile("第\\s*(\\d{1,4})\\s*页");
    private static final Pattern PAGE_EN_PATTERN = Pattern.compile("\\b[Pp]\\s*(\\d{1,4})\\b");
    private static final Pattern PAGE_LABEL_PATTERN = Pattern.compile("(?:页码|page)\\s*[:：]?\\s*(\\d{1,4})", Pattern.CASE_INSENSITIVE);

    public ParsedAnchor parse(String title, String content) {
        String titleText = safe(title);
        String contentText = safe(content);

        // 优先从标题提取“章节锚点”，其次正文逐行提取，最后才回退到通用匹配。
        Optional<String> clause = firstClauseInTitle(titleText)
                .or(() -> firstClauseInContent(contentText));
        Optional<Integer> pageNo = firstPage(titleText).or(() -> firstPage(contentText));
        return new ParsedAnchor(clause.orElse(null), pageNo.orElse(null));
    }

    public ParsedAnchor parseChunk(String chunkContent, String fallbackClauseAnchor, Integer fallbackPageNo) {
        String text = safe(chunkContent);
        Optional<String> clause = firstClauseInContent(text).or(() -> optionalText(fallbackClauseAnchor));
        Optional<Integer> pageNo = firstPage(text).or(() -> Optional.ofNullable(fallbackPageNo));
        return new ParsedAnchor(clause.orElse(null), pageNo.orElse(null));
    }

    private Optional<String> firstClauseInTitle(String text) {
        if (text.isBlank()) {
            return Optional.empty();
        }

        return firstMatch(PREFACE_LINE_PATTERN, text)
                .or(() -> firstMatch(CHAPTER_LINE_PATTERN, text))
                .or(() -> firstMatch(SECTION_LINE_PATTERN, text))
                .or(() -> firstMatch(ARTICLE_LINE_PATTERN, text))
                .or(() -> firstMatch(ZH_LEVEL1_LINE_PATTERN, text, value -> value + "、"))
                .or(() -> firstMatch(ZH_LEVEL2_LINE_PATTERN, text, value -> "（" + value + "）"))
                .or(() -> firstMatch(ARABIC_LEVEL_LINE_PATTERN, text, value -> value + "、"))
                .or(() -> firstMatch(CLAUSE_DECIMAL_PATTERN, text))
                .or(() -> firstMatch(PREFACE_INLINE_PATTERN, text))
                .or(() -> firstMatch(CHAPTER_INLINE_PATTERN, text))
                .or(() -> firstMatch(SECTION_INLINE_PATTERN, text))
                .or(() -> firstMatch(ARTICLE_INLINE_PATTERN, text));
    }

    private Optional<String> firstClauseInContent(String text) {
        if (text.isBlank()) {
            return Optional.empty();
        }

        // 正文中优先提取行首目录式标题，降低普通数字被误判为条款锚点的概率。
        return firstMatch(PREFACE_LINE_PATTERN, text)
                .or(() -> firstMatch(CHAPTER_LINE_PATTERN, text))
                .or(() -> firstMatch(SECTION_LINE_PATTERN, text))
                .or(() -> firstMatch(ARTICLE_LINE_PATTERN, text))
                .or(() -> firstMatch(ZH_LEVEL1_LINE_PATTERN, text, value -> value + "、"))
                .or(() -> firstMatch(ZH_LEVEL2_LINE_PATTERN, text, value -> "（" + value + "）"))
                .or(() -> firstMatch(ARABIC_LEVEL_LINE_PATTERN, text, value -> value + "、"))
                .or(() -> firstMatch(CLAUSE_DECIMAL_PATTERN, text))
                .or(() -> firstMatch(CHAPTER_INLINE_PATTERN, text))
                .or(() -> firstMatch(SECTION_INLINE_PATTERN, text))
                .or(() -> firstMatch(ARTICLE_INLINE_PATTERN, text));
    }

    private Optional<Integer> firstPage(String text) {
        if (text.isBlank()) {
            return Optional.empty();
        }

        Matcher zhMatcher = PAGE_ZH_PATTERN.matcher(text);
        if (zhMatcher.find()) {
            return parseInt(zhMatcher.group(1));
        }

        Matcher enMatcher = PAGE_EN_PATTERN.matcher(text);
        if (enMatcher.find()) {
            return parseInt(enMatcher.group(1));
        }

        Matcher labelMatcher = PAGE_LABEL_PATTERN.matcher(text);
        if (labelMatcher.find()) {
            return parseInt(labelMatcher.group(1));
        }
        return Optional.empty();
    }

    private Optional<Integer> parseInt(String value) {
        try {
            return Optional.of(Integer.parseInt(value));
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    private String safe(String text) {
        return text == null ? "" : text;
    }

    private Optional<String> optionalText(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(value);
    }

    private Optional<String> firstMatch(Pattern pattern, String text) {
        return firstMatch(pattern, text, this::normalizeAnchor);
    }

    private Optional<String> firstMatch(Pattern pattern, String text, java.util.function.Function<String, String> mapper) {
        Matcher matcher = pattern.matcher(text);
        if (!matcher.find()) {
            return Optional.empty();
        }

        String raw = matcher.group(1);
        String mapped = mapper.apply(raw);
        if (mapped == null || mapped.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(mapped);
    }

    private String normalizeAnchor(String raw) {
        return raw == null ? "" : raw.replaceAll("\\s+", "").trim();
    }

    public record ParsedAnchor(String clauseAnchor, Integer pageNo) {
    }
}
