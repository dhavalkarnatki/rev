package com.pms.onboarding.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "uploaded_file")
@Getter
@Setter
public class UploadedFileEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "onboarding_id", nullable = false)
    private UUID onboardingId;

    @Column(name = "raw_file_name", nullable = false)
    private String rawFileName;

    @Column(name = "raw_file_type", nullable = false, length = 20)
    private String rawFileType;

    @Column(name = "uploaded_by")
    private UUID uploadedBy;

    @Column(name = "raw_file")
    private byte[] rawFile;

    @Column(name = "mapping_file")
    private byte[] mappingFile;

    @Column(name = "inbound_file")
    private byte[] inboundFile;
}
