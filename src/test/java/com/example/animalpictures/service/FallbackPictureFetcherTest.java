package com.example.animalpictures.service;

import com.example.animalpictures.domain.AnimalType;
import com.example.animalpictures.source.FetchedPicture;
import com.example.animalpictures.source.PictureSource;
import com.example.animalpictures.source.PictureSourceException;
import org.junit.jupiter.api.Test;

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
