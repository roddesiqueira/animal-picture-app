package com.example.animalpictures.domain;

import java.util.Locale;

public enum AnimalType {
    CAT,
    DOG,
    BEAR;

    /** Case-insensitive lookup used for path variables like "cat" or "Bear". */
    public static AnimalType fromString(String value) {
        return valueOf(value.trim().toUpperCase(Locale.ROOT));
    }
}
