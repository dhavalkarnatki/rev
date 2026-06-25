package com.pms.selfservice.domain.enums;

import lombok.Getter;

@Getter
public enum ConnectivityMethod {
    API_PULL("API Pull", "System actively polls the PMS API for data"),
    API_PUSH("API Push", "PMS pushes data to this system via webhook"),
    SFTP("SFTP", "Secure file transfer over SFTP");

    private final String displayName;
    private final String description;

    ConnectivityMethod(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }
}

