package com.pms.onboarding.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "webhook_config")
@Getter
@Setter
public class WebhookConfigEntity {

    @Id
    private UUID id;

    @Column(name = "onboarding_id", nullable = false)
    private UUID onboardingId;

    @Column(name = "webhook_url")
    private String webhookUrl;

    @Column(name = "auth_method")
    private String authMethod;

    private String username;

    @Column(name = "encrypted_password")
    private String encryptedPassword;
}
