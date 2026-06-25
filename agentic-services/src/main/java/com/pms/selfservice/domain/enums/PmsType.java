package com.pms.selfservice.domain.enums;

import lombok.Getter;

@Getter
public enum PmsType {
    OPERA_CLOUD("Opera Cloud", "Oracle Hospitality Opera Cloud PMS"),
    OPERA_ON_PREM("Opera On-Prem", "Oracle Hospitality Opera 5.x (On-Premises)"),
    MEWS("Mews", "Mews Property Management System"),
    APALEO("Apaleo", "Apaleo Open Hospitality Platform"),
    PROTEL_AIR("Protel Air", "Protel Hotel Software — Air Edition"),
    CLOUDBEDS("Cloudbeds", "Cloudbeds PMS"),
    CLOCK_PMS("Clock PMS+", "Clock PMS+ Property Management System"),
    STAYNTOUCH("StayNTouch", "StayNTouch Rover PMS"),
    INFOR_HMS("Infor HMS", "Infor Hospitality Management Solution"),
    ORACLE_OHIP("Oracle OHIP", "Oracle Hospitality Integration Platform"),
    AGILISYS("Agilysis", "Agilysis Hospitality Integration Platform"),

    CUSTOM("Custom / Other", "Custom or proprietary PMS");

    private final String displayName;
    private final String description;

    PmsType(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }
}

