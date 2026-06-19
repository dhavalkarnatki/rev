package com.pms.onboarding.service.impl;

import com.pms.onboarding.dto.response.SampleFileUploadResponse;
import com.pms.onboarding.exception.BusinessException;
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

import java.io.IOException;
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
        log.info("Uploading sample file: onboardingId={}, fileName={}, fileType={}, type={}, size={}",
                onboarding.getId(), file.getOriginalFilename(), fileType, type, file.getSize());

        UUID fileId = UUID.randomUUID();

        UploadedFileEntity entity = new UploadedFileEntity();
        entity.setId(fileId);
        entity.setOnboardingId(onboarding.getId());
        entity.setRawFileName(file.getOriginalFilename());
        entity.setRawFileType(fileType);
        try {
            entity.setRawFile(file.getBytes());
        } catch (IOException ex) {
            log.error("Failed to read uploaded file", ex);
            throw new IllegalStateException("Failed to read uploaded file", ex);
        }
        uploadedFileRepository.save(entity);

        log.info("Sample file saved: fileId={}", fileId);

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
}
