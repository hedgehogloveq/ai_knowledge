package com.hydro.api.service.etl;

import com.hydro.api.dto.RagDocumentItem;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

@Component
public class RagChunkingEtlPipeline {

    private static final int SPLIT_LOOKBACK = 160;
    private static final int HEADING_SPLIT_LOOKBACK = 240;
    private static final int MIN_SAFE_CHUNK_SIZE = 200;
    private static final int MIN_SAFE_CHUNK_LENGTH = 40;

    private static final Pattern PAGE_NUMBER_LINE_PATTERN = Pattern.compile("^\\s*\\d{1,4}\\s*$");
    private static final Pattern HEADING_LINE_PATTERN = Pattern.compile(
            "^(前\\s*言|引\\s*言|绪\\s*论|总\\s*则|"
                    + "第\\s*[一二三四五六七八九十百千零〇0-9]+\\s*(章|节|条)|"
                    + "[一二三四五六七八九十百千零〇]{1,4}\\s*[、.．]|"
                    + "[（(]\\s*[一二三四五六七八九十百千零〇]{1,4}\\s*[）)]|"
                    + "\\d{1,3}\\s*[、.．)])(?:\\s+.*)?$"
    );

    private final int chunkSize;
    private final int chunkOverlap;
    private final int minChunkLength;

    public RagChunkingEtlPipeline(
            @Value("${hydro.rag.chunk.size:900}") int chunkSize,
            @Value("${hydro.rag.chunk.overlap:160}") int chunkOverlap,
            @Value("${hydro.rag.chunk.min-length:240}") int minChunkLength) {
        this.chunkSize = Math.max(chunkSize, MIN_SAFE_CHUNK_SIZE);
        this.chunkOverlap = Math.max(0, Math.min(chunkOverlap, this.chunkSize - 1));
        this.minChunkLength = Math.max(MIN_SAFE_CHUNK_LENGTH, Math.min(minChunkLength, this.chunkSize));
    }

    public List<Chunk> chunk(RagDocumentItem item) {
        String normalized = normalize(item.getContent());
        if (normalized.isBlank()) {
            return List.of();
        }

        List<RawChunk> rawChunks = split(normalized);
        List<Chunk> chunks = new ArrayList<>(rawChunks.size());
        int total = rawChunks.size();
        for (int i = 0; i < rawChunks.size(); i++) {
            RawChunk raw = rawChunks.get(i);
            String chunkId = item.getDocId() + "#" + String.format("%04d", i + 1);
            chunks.add(new Chunk(chunkId, i + 1, total, raw.text(), raw.startOffset(), raw.endOffset()));
        }
        return chunks;
    }

    private List<RawChunk> split(String text) {
        List<RawChunk> chunks = new ArrayList<>();
        int length = text.length();
        int start = skipLeadingWhitespace(text, 0);

        // 采用“固定窗口 + 重叠 + 边界回溯”的切分策略，兼顾召回与上下文完整性。
        while (start < length) {
            int candidateEnd = Math.min(start + chunkSize, length);
            int split = findBestSplit(text, start, candidateEnd, length);

            int chunkStart = skipLeadingWhitespace(text, start);
            int chunkEnd = skipTrailingWhitespace(text, split);
            if (chunkEnd <= chunkStart) {
                start = Math.max(start + 1, split);
                continue;
            }

            chunks.add(new RawChunk(text.substring(chunkStart, chunkEnd), chunkStart, chunkEnd));

            if (split >= length) {
                break;
            }

            int nextStart = Math.max(chunkStart + 1, split - chunkOverlap);
            start = skipLeadingWhitespace(text, nextStart);
        }

        return chunks;
    }

    private int findBestSplit(String text, int start, int candidateEnd, int fullLength) {
        if (candidateEnd >= fullLength) {
            return fullLength;
        }

        int minStart = Math.max(start + minChunkLength, candidateEnd - SPLIT_LOOKBACK);
        if (minStart >= candidateEnd) {
            return candidateEnd;
        }

        int headingSplit = findHeadingBoundary(text, minStart, candidateEnd);
        if (headingSplit > 0) {
            return headingSplit;
        }

        // 优先在句号、换行、分号等语义边界截断，降低 chunk 语义断裂概率。
        for (int i = candidateEnd - 1; i >= minStart; i--) {
            if (isBoundary(text.charAt(i))) {
                return i + 1;
            }
        }
        return candidateEnd;
    }

    private boolean isBoundary(char c) {
        return c == '\n'
                || c == '.'
                || c == ';'
                || c == '!'
                || c == '?'
                || c == ':'
                || c == '。'
                || c == '；'
                || c == '！'
                || c == '？'
                || c == '：';
    }

    private int findHeadingBoundary(String text, int minStart, int candidateEnd) {
        int lookbackStart = Math.max(minStart, candidateEnd - HEADING_SPLIT_LOOKBACK);
        for (int i = candidateEnd - 1; i >= lookbackStart; i--) {
            if (text.charAt(i) != '\n') {
                continue;
            }
            int nextStart = skipLeadingWhitespace(text, i + 1);
            if (nextStart >= text.length()) {
                continue;
            }
            int lineEnd = findLineEnd(text, nextStart);
            String line = text.substring(nextStart, lineEnd).trim();
            if (isHeadingLine(line)) {
                // 在标题行前切分，避免把章节标题放到上一个 chunk 尾部。
                return i + 1;
            }
        }
        return -1;
    }

    private int findLineEnd(String text, int fromIndex) {
        int idx = text.indexOf('\n', fromIndex);
        return idx >= 0 ? idx : text.length();
    }

    private int skipLeadingWhitespace(String text, int start) {
        int i = Math.max(0, start);
        while (i < text.length() && Character.isWhitespace(text.charAt(i))) {
            i++;
        }
        return i;
    }

    private int skipTrailingWhitespace(String text, int endExclusive) {
        int i = Math.min(endExclusive, text.length());
        while (i > 0 && Character.isWhitespace(text.charAt(i - 1))) {
            i--;
        }
        return i;
    }

    private String normalize(String content) {
        if (content == null) {
            return "";
        }

        String unified = content
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace('\u00A0', ' ')
                .replaceAll("[\\t\\x0B\\f]+", " ");

        String[] lines = unified.split("\n");
        StringBuilder builder = new StringBuilder(unified.length());
        boolean previousWasHeading = false;

        for (String rawLine : lines) {
            String line = compactLine(rawLine);
            if (line.isBlank()) {
                appendParagraphBreak(builder);
                previousWasHeading = false;
                continue;
            }
            if (isPageNumberLine(line)) {
                // 过滤掉 PDF 常见“单独页码行”，例如 52 / 53。
                continue;
            }

            boolean headingLine = isHeadingLine(line);
            if (builder.length() == 0) {
                builder.append(line);
            } else if (headingLine) {
                appendParagraphBreak(builder);
                builder.append(line);
            } else if (previousWasHeading || endsWithSentenceBoundary(builder)) {
                builder.append('\n').append(line);
            } else {
                // 将段内硬换行拼接回连续文本，减少“建\n设”类断裂。
                appendSoftWrappedLine(builder, line);
            }
            previousWasHeading = headingLine;
        }

        return builder.toString()
                .replaceAll("\n{3,}", "\n\n")
                .trim();
    }

    private String compactLine(String line) {
        if (line == null) {
            return "";
        }
        return line.trim().replaceAll("\\s{2,}", " ");
    }

    private boolean isPageNumberLine(String line) {
        return PAGE_NUMBER_LINE_PATTERN.matcher(line).matches();
    }

    private boolean isHeadingLine(String line) {
        if (line == null || line.isBlank()) {
            return false;
        }
        return HEADING_LINE_PATTERN.matcher(line.trim()).matches();
    }

    private void appendParagraphBreak(StringBuilder builder) {
        if (builder.isEmpty()) {
            return;
        }

        int len = builder.length();
        if (len >= 2 && builder.charAt(len - 1) == '\n' && builder.charAt(len - 2) == '\n') {
            return;
        }
        if (builder.charAt(len - 1) == '\n') {
            builder.append('\n');
        } else {
            builder.append("\n\n");
        }
    }

    private boolean endsWithSentenceBoundary(StringBuilder builder) {
        if (builder.isEmpty()) {
            return false;
        }

        int idx = builder.length() - 1;
        while (idx >= 0 && Character.isWhitespace(builder.charAt(idx))) {
            idx--;
        }
        if (idx < 0) {
            return false;
        }

        char c = builder.charAt(idx);
        return c == '。' || c == '！' || c == '？' || c == '；'
                || c == '.' || c == '!' || c == '?' || c == ';';
    }

    private void appendSoftWrappedLine(StringBuilder builder, String line) {
        if (builder.isEmpty()) {
            builder.append(line);
            return;
        }

        char last = builder.charAt(builder.length() - 1);
        if (last == '\n') {
            builder.append(line);
            return;
        }

        char first = line.charAt(0);
        if (needsSpaceBetween(last, first)) {
            builder.append(' ');
        }
        builder.append(line);
    }

    private boolean needsSpaceBetween(char left, char right) {
        return isAsciiWordChar(left) && isAsciiWordChar(right);
    }

    private boolean isAsciiWordChar(char c) {
        return c <= 127 && Character.isLetterOrDigit(c);
    }

    public record Chunk(
            String chunkId,
            int index,
            int total,
            String text,
            int startOffset,
            int endOffset) {
    }

    private record RawChunk(String text, int startOffset, int endOffset) {
    }
}
