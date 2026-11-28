package com.example.animalpictures.service;

import com.example.animalpictures.domain.AnimalType;
import com.example.animalpictures.source.FetchedPicture;
import com.example.animalpictures.source.PictureSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Tries the sources of an animal in order and returns the first picture that works. */
public class FallbackPictureFetcher {

    private static final Logger log = LoggerFactory.getLogger(FallbackPictureFetcher.class);

    private final Map<AnimalType, List<PictureSource>> sourcesByAnimal;

    public FallbackPictureFetcher(Map<AnimalType, List<PictureSource>> sourcesByAnimal) {
        this.sourcesByAnimal = Map.copyOf(sourcesByAnimal);
    }

    public FetchedPicture fetch(AnimalType animal) {
        List<String> failures = new ArrayList<>();

        for (PictureSource source : sourcesByAnimal.getOrDefault(animal, List.of())) {
            try {
                FetchedPicture picture = source.fetch();
                log.info("Fetched {} picture from {} ({})", animal, source.name(), picture.sourceUrl());
                return picture;
            } catch (RuntimeException e) {
                // Any failure of one source is a reason to try the next one, not to fail the request
                log.warn("Source {} failed for {}: {}", source.name(), animal, e.getMessage());
                failures.add(source.name() + " -> " + e.getMessage());
            }
        }

        throw new AllSourcesFailedException(animal, failures);
    }

    /** The sources of an animal, in the order they are tried (used by the live API checks). */
    public List<PictureSource> sourcesFor(AnimalType animal) {
        return sourcesByAnimal.getOrDefault(animal, List.of());
    }
}
