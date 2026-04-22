package com.hydro.api.service.etl;

import com.hydro.api.dto.RagDocumentItem;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class RagChunkingEtlPipeline {

    private static final int SPLIT_LOOKBACK = 160;
    private static final int MIN_SAFE_CHUNK_SIZE = 200;
    private static final int MIN_SAFE_CHUNK_LENGTH = 40;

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

        for (int i = candidateEnd - 1; i >= minStart; i--) {
            if (isBoundary(text.charAt(i))) {
                return i + 1;
            }
        }
        return candidateEnd;
    }

    private boolean isBoundary(char c) {
        return c == '\n' || c == '.' || c == ';' || c == '!' || c == '?' || c == ':';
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
        return content
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replaceAll("[\\t\\x0B\\f]+", " ")
                .replaceAll("\n{3,}", "\n\n")
                .trim();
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
