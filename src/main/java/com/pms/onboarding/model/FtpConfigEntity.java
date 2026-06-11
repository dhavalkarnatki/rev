package com.pms.onboarding.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "ftp_config")
@Getter
@Setter
public class FtpConfigEntity {

    @Id
    private UUID id;

    @Column(name = "onboarding_id", nullable = false)
    private UUID onboardingId;

    private String host;
    private Integer port;
    private String username;

    @Column(name = "encrypted_password")
    private String encryptedPassword;

    @Column(name = "folder_path")
    private String folderPath;

    @Column(name = "file_format")
    private String fileFormat;

    private String frequency;
}
