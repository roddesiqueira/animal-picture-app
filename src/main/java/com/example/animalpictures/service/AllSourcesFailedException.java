package com.example.animalpictures.service;

import com.example.animalpictures.domain.AnimalType;

import java.util.List;

public class AllSourcesFailedException extends RuntimeException {

    public AllSourcesFailedException(AnimalType animal, List<String> failures) {
        super("All picture sources failed for " + animal.name().toLowerCase() + ": " + String.join("; ", failures));
    }
}
