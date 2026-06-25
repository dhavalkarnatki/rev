package com.pms.selfservice.util;

import com.pms.selfservice.config.FileUploadProperties;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Objects;

/**
 * Validates uploaded sample files for size, content type, and extension.
 * Prevents path traversal and oversized uploads.
 */
public final class FileValidationUtils {

    private FileValidationUtils() {}

    /**
     * Validates a multipart file against configured constraints.
     *
     * @throws IllegalArgumentException with a descriptive message if invalid
     */
    public static void validate(MultipartFile file, FileUploadProperties props) {
        if (file == null || file.isEmpty()) return; // optional file — callers check if required

        // Size check
        long maxBytes = (long) props.getMaxSizeMb() * 1024 * 1024;
        if (file.getSize() > maxBytes) {
            throw new IllegalArgumentException(
                "File size " + file.getSize() + " bytes exceeds limit of " + props.getMaxSizeMb() + " MB");
        }

        // Path traversal / filename safety
        String originalName = sanitizeFilename(file.getOriginalFilename());
        if (originalName == null || originalName.isBlank()) {
            throw new IllegalArgumentException("File must have a valid filename");
        }

        // Extension check
        String ext = getExtension(originalName);
        if (!props.getAllowedExtensions().contains(ext.toLowerCase())) {
            throw new IllegalArgumentException(
                "File extension '." + ext + "' is not allowed. Allowed: " + props.getAllowedExtensions());
        }

        // Content-type check
        String contentType = Objects.toString(file.getContentType(), "application/octet-stream");
        boolean typeOk = props.getAllowedContentTypes().stream()
            .anyMatch(allowed -> contentType.startsWith(allowed));
        if (!typeOk) {
            throw new IllegalArgumentException(
                "Content type '" + contentType + "' is not allowed. Allowed: " + props.getAllowedContentTypes());
        }
    }

    /**
     * Validates an optional output template file used as a target shape for XSLT generation.
     * We intentionally keep this separate from {@link #validate(MultipartFile, FileUploadProperties)}
     * so we don't loosen sampleFile constraints.
     */
    public static void validateOutputTemplate(MultipartFile file, int maxSizeMb) {
        if (file == null || file.isEmpty()) return;

        long maxBytes = (long) maxSizeMb * 1024 * 1024;
        if (file.getSize() > maxBytes) {
            throw new IllegalArgumentException(
                "Output template size " + file.getSize() + " bytes exceeds limit of " + maxSizeMb + " MB");
        }

        String originalName = sanitizeFilename(file.getOriginalFilename());
        if (originalName == null || originalName.isBlank()) {
            throw new IllegalArgumentException("Output template must have a valid filename");
        }

        String ext = getExtension(originalName).toLowerCase();
        List<String> allowedExt = List.of("xml", "xsd", "txt", "xslt", "xsl", "json");
        if (!allowedExt.contains(ext)) {
            throw new IllegalArgumentException(
                "Output template extension '." + ext + "' is not allowed. Allowed: " + allowedExt);
        }
    }

    /**
     * Validates an optional reference XSLT file used as a style guide for XSLT generation.
     * Allows XSLT-specific extensions in addition to generic XML.
     */
    public static void validateReferenceXslt(MultipartFile file, int maxSizeMb) {
        if (file == null || file.isEmpty()) return;

        long maxBytes = (long) maxSizeMb * 1024 * 1024;
        if (file.getSize() > maxBytes) {
            throw new IllegalArgumentException(
                "Reference XSLT size " + file.getSize() + " bytes exceeds limit of " + maxSizeMb + " MB");
        }

        String originalName = sanitizeFilename(file.getOriginalFilename());
        if (originalName == null || originalName.isBlank()) {
            throw new IllegalArgumentException("Reference XSLT must have a valid filename");
        }

        String ext = getExtension(originalName).toLowerCase();
        List<String> allowedExt = List.of("xslt", "xsl", "xml", "txt");
        if (!allowedExt.contains(ext)) {
            throw new IllegalArgumentException(
                "Reference XSLT extension '." + ext + "' is not allowed. Allowed: " + allowedExt);
        }
    }

    public static String sanitizeFilename(String filename) {
        if (filename == null) return null;
        // Strip path separators to prevent traversal
        return filename.replaceAll("[/\\\\]", "_").trim();
    }

    public static String getExtension(String filename) {
        if (filename == null) return "";
        int dot = filename.lastIndexOf('.');
        return dot >= 0 ? filename.substring(dot + 1) : "";
    }

    /** Read up to maxChars from file, safely */
    public static String readSampleContent(MultipartFile file, int maxChars) {
        if (file == null || file.isEmpty()) return "";
        try {
            byte[] bytes = file.getBytes();
            String content = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
            return content.length() > maxChars ? content.substring(0, maxChars) : content;
        } catch (Exception e) {
            return "";
        }
    }
}

