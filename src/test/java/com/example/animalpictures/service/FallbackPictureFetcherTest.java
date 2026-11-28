package com.example.animalpictures.service;

import com.example.animalpictures.domain.AnimalType;
import com.example.animalpictures.source.FetchedPicture;
import com.example.animalpictures.source.PictureSource;
import com.example.animalpictures.source.PictureSourceException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FallbackPictureFetcherTest {

    @Test
    void usesNextSourceWhenPrimaryFails() {
        var fetcher = new FallbackPictureFetcher(Map.of(AnimalType.CAT, List.of(
                failing("placekitten", "HTTP 521"),
                working("cataas"))));

        FetchedPicture picture = fetcher.fetch(AnimalType.CAT);

        assertThat(picture.sourceName()).isEqualTo("cataas");
    }

    @Test
    void doesNotCallFallbackWhenPrimaryWorks() {
        var fetcher = new FallbackPictureFetcher(Map.of(AnimalType.BEAR, List.of(
                working("placebear"),
                failing("fallback", "should not be called"))));

        assertThat(fetcher.fetch(AnimalType.BEAR).sourceName()).isEqualTo("placebear");
    }

    @Test
    void throwsWithAllReasonsWhenEverySourceFails() {
        var fetcher = new FallbackPictureFetcher(Map.of(AnimalType.DOG, List.of(
                failing("place.dog", "HTTP 530"),
                failing("dog.ceo", "request failed: timed out"))));

        assertThatThrownBy(() -> fetcher.fetch(AnimalType.DOG))
                .isInstanceOf(AllSourcesFailedException.class)
                .hasMessageContaining("place.dog -> HTTP 530")
                .hasMessageContaining("dog.ceo -> request failed: timed out");
    }

    @Test
    void triesARecentlyFailedSourceLastUntilTheCooldownEnds() {
        var clock = new AdjustableClock();
        var placekitten = new CountingSource("placekitten", true);
        var thecatapi = new CountingSource("thecatapi", false);
        var fetcher = new FallbackPictureFetcher(Map.of(AnimalType.CAT, List.of(placekitten, thecatapi)),
                Duration.ofSeconds(60), clock);

        fetcher.fetch(AnimalType.CAT);
        clock.advance(Duration.ofSeconds(30));
        fetcher.fetch(AnimalType.CAT);

        // The second request went straight to the source that works
        assertThat(placekitten.calls).isEqualTo(1);
        assertThat(thecatapi.calls).isEqualTo(2);

        clock.advance(Duration.ofSeconds(31));
        fetcher.fetch(AnimalType.CAT);

        // Cooldown over: the primary gets another chance
        assertThat(placekitten.calls).isEqualTo(2);
    }

    @Test
    void stillTriesARecentlyFailedSourceWhenNothingElseWorks() {
        var placebear = new CountingSource("placebear", true);
        var fetcher = new FallbackPictureFetcher(Map.of(AnimalType.BEAR, List.of(placebear)),
                Duration.ofSeconds(60), new AdjustableClock());

        assertThatThrownBy(() -> fetcher.fetch(AnimalType.BEAR)).isInstanceOf(AllSourcesFailedException.class);
        placebear.failing = false;

        // Still inside the cooldown, but it is the only source: it is tried, not skipped
        assertThat(fetcher.fetch(AnimalType.BEAR).sourceName()).isEqualTo("placebear");
    }

    private static final class CountingSource implements PictureSource {
        private final String name;
        private boolean failing;
        private int calls;

        private CountingSource(String name, boolean failing) {
            this.name = name;
            this.failing = failing;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public FetchedPicture fetch() {
            calls++;
            if (failing) {
                throw new PictureSourceException("request failed: HTTP connect timed out");
            }
            return new FetchedPicture(new byte[]{1, 2, 3}, "image/jpeg", name, "https://example.test/" + name);
        }
    }

    private static final class AdjustableClock extends Clock {
        private Instant now = Instant.parse("2026-11-28T12:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    private static PictureSource working(String name) {
        return new FakeSource(name, null);
    }

    private static PictureSource failing(String name, String reason) {
        return new FakeSource(name, reason);
    }

    private record FakeSource(String name, String failureReason) implements PictureSource {
        @Override
        public FetchedPicture fetch() {
            if (failureReason != null) {
                throw new PictureSourceException(failureReason);
            }
            return new FetchedPicture(new byte[]{1, 2, 3}, "image/jpeg", name, "https://example.test/" + name);
        }
    }
}
