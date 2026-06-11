package com.pms.onboarding.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;
import java.util.UUID;

@Entity
@Table(name = "api_connection")
@Getter
@Setter
public class ApiConnectionEntity {

    @Id
    private UUID id;

    @Column(name = "connection_id", nullable = false)
    private UUID connectionId;

    private String username;

    @Column(name = "encrypted_password")
    private String encryptedPassword;

    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, String> headers;
}
