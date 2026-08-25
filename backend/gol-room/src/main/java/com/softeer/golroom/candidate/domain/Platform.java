package com.softeer.golroom.candidate.domain;

public enum Platform {

    YANOLJA("야놀자"),
    YEOGI("여기어때"),
    AIRBNB("에어비앤비");

    private final String label;

    Platform(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
