package com.pms.onboarding.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "connection_config")
@Getter
@Setter
public class ConnectionConfigEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "onboarding_id", nullable = false)
    private UUID onboardingId;

    @Column(name = "connection_type", nullable = false, length = 20)
    private String connectionType;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "connection_config")
    private Map<String, Object> connectionConfig;

    @Column(length = 50)
    private String status;

    @Column(name = "created_at")
    private Instant createdAt;

    @Column(name = "updated_at")
    private Instant updatedAt;
}
