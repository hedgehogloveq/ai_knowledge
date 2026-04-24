package com.hydro.api.service.file;

import org.apache.tika.Tika;
import org.apache.tika.metadata.Metadata;
import org.apache.tika.metadata.TikaCoreProperties;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

@Component
public class DocumentTextExtractor {

    private final Tika tika = new Tika();

    public String extractText(byte[] fileBytes, String fileName) {
        try (InputStream inputStream = new ByteArrayInputStream(fileBytes)) {
            Metadata metadata = new Metadata();
            metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY, fileName);
            return tika.parseToString(inputStream, metadata);
        } catch (Exception ex) {
            throw new IllegalStateException("文件解析失败: " + rootMessage(ex), ex);
        }
    }

    private String rootMessage(Throwable throwable) {
        Throwable cursor = throwable;
        while (cursor.getCause() != null) {
            cursor = cursor.getCause();
        }
        String message = cursor.getMessage();
        return (message == null || message.isBlank()) ? IOException.class.getSimpleName() : message;
    }
}
