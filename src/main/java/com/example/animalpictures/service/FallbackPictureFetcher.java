package com.example.animalpictures.service;

import com.example.animalpictures.domain.AnimalType;
import com.example.animalpictures.source.FetchedPicture;
import com.example.animalpictures.source.PictureSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Tries the sources of an animal in order and returns the first picture that works.
 * A source that has just failed is tried last for a while, so a source that is down
 * does not slow down every request.
 */
public class FallbackPictureFetcher {

    private static final Logger log = LoggerFactory.getLogger(FallbackPictureFetcher.class);

    private final Map<AnimalType, List<PictureSource>> sourcesByAnimal;
    private final Duration failureCooldown;
    private final Clock clock;

    /** Sources that failed recently, with the moment they go back to their normal position. */
    private final Map<PictureSource, Instant> triedLastUntil = new ConcurrentHashMap<>();

    /** Without cooldown: sources are always tried in the configured order. */
    public FallbackPictureFetcher(Map<AnimalType, List<PictureSource>> sourcesByAnimal) {
        this(sourcesByAnimal, Duration.ZERO, Clock.systemUTC());
    }

    public FallbackPictureFetcher(Map<AnimalType, List<PictureSource>> sourcesByAnimal,
                                  Duration failureCooldown, Clock clock) {
        this.sourcesByAnimal = Map.copyOf(sourcesByAnimal);
        this.failureCooldown = failureCooldown;
        this.clock = clock;
    }

    public FetchedPicture fetch(AnimalType animal) {
        List<String> failures = new ArrayList<>();

        for (PictureSource source : inOrderToTry(animal)) {
            try {
                FetchedPicture picture = source.fetch();
                triedLastUntil.remove(source);
                log.info("Fetched {} picture from {} ({})", animal, source.name(), picture.sourceUrl());
                return picture;
            } catch (RuntimeException e) {
                // Any failure of one source is a reason to try the next one, not to fail the request
                log.warn("Source {} failed for {}: {}", source.name(), animal, e.getMessage());
                failures.add(source.name() + " -> " + e.getMessage());
                triedLastUntil.put(source, clock.instant().plus(failureCooldown));
            }
        }

        throw new AllSourcesFailedException(animal, failures);
    }

    /** The sources of an animal, in the configured order (used by the live API checks). */
    public List<PictureSource> sourcesFor(AnimalType animal) {
        return sourcesByAnimal.getOrDefault(animal, List.of());
    }

    /**
     * Configured order, with recently failed sources moved to the end. They are not skipped:
     * if nothing else works they are still tried, so a request never fails without trying everything.
     */
    private List<PictureSource> inOrderToTry(AnimalType animal) {
        Instant now = clock.instant();
        Map<Boolean, List<PictureSource>> byRecentFailure = sourcesFor(animal).stream()
                .collect(Collectors.partitioningBy(source -> failedRecently(source, now)));
        return Stream.concat(byRecentFailure.get(false).stream(), byRecentFailure.get(true).stream()).toList();
    }

    private boolean failedRecently(PictureSource source, Instant now) {
        Instant until = triedLastUntil.get(source);
        return until != null && now.isBefore(until);
    }
}
