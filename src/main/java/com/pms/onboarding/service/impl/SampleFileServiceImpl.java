package com.pms.onboarding.service.impl;

import com.pms.onboarding.dto.response.SampleFileUploadResponse;
import com.pms.onboarding.model.OnboardingEntity;
import com.pms.onboarding.model.UploadedFileEntity;
import com.pms.onboarding.repository.UploadedFileJpaRepository;
import com.pms.onboarding.service.OnboardingLookupService;
import com.pms.onboarding.service.SampleFileService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.pms.onboarding.exception.BusinessException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SampleFileServiceImpl implements SampleFileService {

    private static final Logger log = LoggerFactory.getLogger(SampleFileServiceImpl.class);

    private final OnboardingLookupService onboardingLookup;
    private final UploadedFileJpaRepository uploadedFileRepository;

    private static final Set<String> ALLOWED_TYPES = Set.of("input", "output");

    @Override
    @Transactional
    public SampleFileUploadResponse uploadSampleFile(String onboardingId, MultipartFile file, String fileType, String type) {
        if (!ALLOWED_TYPES.contains(type)) {
            throw new BusinessException("INVALID_FILE_TYPE", "type must be 'input' or 'output'");
        }

        OnboardingEntity onboarding = onboardingLookup.requireByIdentifier(onboardingId);
        log.info("Uploading sample file: onboardingCode={}, fileName={}, fileType={}, type={}, size={}",
                onboarding.getOnboardingCode(), file.getOriginalFilename(), fileType, type, file.getSize());

        UUID fileId = UUID.randomUUID();
        String storagePath = storeFile(onboarding.getOnboardingCode(), type, file);

        UploadedFileEntity entity = new UploadedFileEntity();
        entity.setId(fileId);
        entity.setOnboardingId(onboarding.getId());
        entity.setFileName(file.getOriginalFilename());
        entity.setFileType(fileType);
        entity.setStoragePath(storagePath);
        entity.setUploadedAt(Instant.now());
        uploadedFileRepository.save(entity);

        log.info("Sample file saved: fileId={}, storagePath={}", fileId, storagePath);

        return new SampleFileUploadResponse(
                fileId.toString(),
                file.getOriginalFilename(),
                estimateRecordCount(fileType, file.getSize()),
                file.getSize()
        );
    }

    private int estimateRecordCount(String fileType, long fileSize) {
        if ("CSV".equalsIgnoreCase(fileType)) {
            return (int) Math.max(1, fileSize / 167);
        }
        return 0;
    }

    private String storeFile(String onboardingCode, String type, MultipartFile file) {
        Path destination = Path.of("./uploads", onboardingCode, type, file.getOriginalFilename());
        try {
            Files.createDirectories(destination.getParent());
            file.transferTo(destination);
            log.debug("File stored at: {}", destination);
            return destination.toString();
        } catch (IOException ex) {
            log.error("Failed to store file: {}", destination, ex);
            throw new IllegalStateException("Failed to store uploaded file", ex);
        }
    }
}
