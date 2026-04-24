package com.hydro.api.service.file;

import com.hydro.api.dto.RagFileIngestSubmitResponse;
import com.hydro.api.dto.RagFileIngestTaskStatusResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.Instant;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class RagFileIngestService {

    private static final String DEFAULT_SPECIALTY = "basin-planning";
    private static final String DEFAULT_SOURCE = "上传文档";
    private static final Set<String> SUPPORTED_EXTENSIONS = Set.of("pdf", "doc", "docx");

    private final long maxFileSizeBytes;
    private final RagFileIngestAsyncProcessor asyncProcessor;
    private final ConcurrentMap<String, FileIngestTask> taskStore = new ConcurrentHashMap<>();

    public RagFileIngestService(
            @Value("${hydro.rag.file-ingest.max-file-size-bytes:20971520}") long maxFileSizeBytes,
            RagFileIngestAsyncProcessor asyncProcessor) {
        this.maxFileSizeBytes = maxFileSizeBytes;
        this.asyncProcessor = asyncProcessor;
    }

    public RagFileIngestSubmitResponse submit(MultipartFile file,
                                              String specialty,
                                              String source,
                                              String docId,
                                              String title) {
        validateFile(file);
        String fileName = normalizeFileName(file.getOriginalFilename());
        String extension = resolveExtension(fileName);
        validateExtension(extension);

        validateFileSize(file.getSize());
        byte[] fileBytes = readFileBytes(file);

        String taskId = UUID.randomUUID().toString();
        String resolvedDocId = hasText(docId) ? docId : "doc-" + UUID.randomUUID();
        String resolvedSpecialty = hasText(specialty) ? specialty : DEFAULT_SPECIALTY;
        String resolvedSource = hasText(source) ? source : DEFAULT_SOURCE;
        String resolvedTitle = hasText(title) ? title : stripExtension(fileName);

        FileIngestTask task = new FileIngestTask(
                taskId,
                fileName,
                resolvedDocId,
                resolvedSpecialty,
                resolvedSource
        );
        taskStore.put(taskId, task);

        // 先登记任务再异步执行，避免并发下“提交成功但查不到任务”的短暂窗口。
        asyncProcessor.process(task, fileBytes, resolvedTitle);
        return new RagFileIngestSubmitResponse(taskId, task.getStatus().name(), "文件已接收，正在异步解析并入库。");
    }

    public RagFileIngestTaskStatusResponse getTaskStatus(String taskId) {
        FileIngestTask task = taskStore.get(taskId);
        if (task == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "任务不存在: " + taskId);
        }

        return new RagFileIngestTaskStatusResponse(
                task.getTaskId(),
                task.getStatus().name(),
                task.getFileName(),
                task.getDocId(),
                task.getSpecialty(),
                task.getSource(),
                task.getIngestedChunks(),
                task.getErrorMessage(),
                toIso(task.getCreatedAt()),
                toIso(task.getStartedAt()),
                toIso(task.getFinishedAt())
        );
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "上传文件不能为空。");
        }
    }

    private void validateExtension(String extension) {
        if (!SUPPORTED_EXTENSIONS.contains(extension)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "仅支持 pdf/doc/docx 文件。当前扩展名: " + extension
            );
        }
    }

    private void validateFileSize(long fileSizeBytes) {
        if (fileSizeBytes > maxFileSizeBytes) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "文件过大，当前上限为 " + maxFileSizeBytes + " bytes。"
            );
        }
    }

    private byte[] readFileBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "读取上传文件失败。", ex);
        }
    }

    private String normalizeFileName(String fileName) {
        if (!hasText(fileName)) {
            return "unnamed.pdf";
        }
        String normalized = fileName.trim().replace("\\", "/");
        int index = normalized.lastIndexOf('/');
        return index >= 0 ? normalized.substring(index + 1) : normalized;
    }

    private String resolveExtension(String fileName) {
        int index = fileName.lastIndexOf('.');
        if (index < 0 || index == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(index + 1).toLowerCase(Locale.ROOT);
    }

    private String stripExtension(String fileName) {
        int index = fileName.lastIndexOf('.');
        if (index <= 0) {
            return fileName;
        }
        return fileName.substring(0, index);
    }

    private String toIso(Instant instant) {
        return instant == null ? null : instant.toString();
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
