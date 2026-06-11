package com.pms.onboarding.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "connection_config")
@Getter
@Setter
public class ConnectionConfigEntity {

    @Id
    private UUID id;

    @Column(name = "onboarding_id", nullable = false)
    private UUID onboardingId;

    @Column(name = "connection_type")
    private String connectionType;

    @Column(name = "auth_type")
    private String authType;

    @Column(name = "endpoint_url")
    private String endpointUrl;

    @Column(name = "connection_timeout")
    private Integer connectionTimeout;

    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
