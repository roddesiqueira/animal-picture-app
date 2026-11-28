package com.example.animalpictures.service;

import com.example.animalpictures.domain.AnimalType;
import com.example.animalpictures.domain.Picture;
import com.example.animalpictures.domain.PictureRepository;
import com.example.animalpictures.source.FetchedPicture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PictureServiceTest {

    private final FallbackPictureFetcher fetcher = mock(FallbackPictureFetcher.class);
    private final PictureRepository repository = mock(PictureRepository.class);
    private final PictureService service = new PictureService(fetcher, repository);

    @BeforeEach
    void setUp() {
        when(repository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void savesAllRequestedPictures() {
        when(fetcher.fetch(AnimalType.BEAR)).thenReturn(picture());

        List<Picture> saved = service.fetchAndSave(AnimalType.BEAR, 3);

        assertThat(saved).hasSize(3).allSatisfy(p -> {
            assertThat(p.getAnimalType()).isEqualTo(AnimalType.BEAR);
            assertThat(p.getSource()).isEqualTo("placebear");
        });
    }

    @Test
    void savesNothingWhenAnyPictureFails() {
        when(fetcher.fetch(AnimalType.DOG))
                .thenReturn(picture())
                .thenThrow(new AllSourcesFailedException(AnimalType.DOG, List.of("dog.ceo -> HTTP 500")));

        assertThatThrownBy(() -> service.fetchAndSave(AnimalType.DOG, 3))
                .isInstanceOf(AllSourcesFailedException.class);
        verify(repository, never()).saveAll(any());
    }

    @Test
    void fetchesPicturesInParallel() {
        // Each fetch waits until all three are in flight: this only completes if they run concurrently
        CountDownLatch allStarted = new CountDownLatch(3);
        when(fetcher.fetch(AnimalType.CAT)).thenAnswer(invocation -> {
            allStarted.countDown();
            if (!allStarted.await(2, TimeUnit.SECONDS)) {
                throw new IllegalStateException("fetches did not run in parallel");
            }
            return picture();
        });

        assertThat(service.fetchAndSave(AnimalType.CAT, 3)).hasSize(3);
    }

    private static FetchedPicture picture() {
        return new FetchedPicture(new byte[]{1, 2, 3}, "image/jpeg", "placebear", "https://placebear.com/400/310");
    }
}
