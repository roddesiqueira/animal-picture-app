package com.example.animalpictures.service;

import com.example.animalpictures.domain.AnimalType;
import com.example.animalpictures.domain.Picture;
import com.example.animalpictures.domain.PictureRepository;
import com.example.animalpictures.source.FetchedPicture;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

@Service
public class PictureService {

    private final FallbackPictureFetcher fetcher;
    private final PictureRepository repository;

    public PictureService(FallbackPictureFetcher fetcher, PictureRepository repository) {
        this.fetcher = fetcher;
        this.repository = repository;
    }

    /**
     * Downloads {@code count} pictures in parallel and stores them all, or none:
     * if any picture can't be fetched from any source, nothing is saved.
     */
    public List<Picture> fetchAndSave(AnimalType animal, int count) {
        // Downloads happen before touching the database, so no transaction is held open during HTTP calls
        List<Picture> pictures = fetchInParallel(animal, count).stream()
                .map(fetched -> new Picture(animal, fetched.data(), fetched.contentType(),
                        fetched.sourceName(), fetched.sourceUrl()))
                .toList();

        // saveAll runs in a single transaction
        return repository.saveAll(pictures);
    }

    public Picture findLatest(AnimalType animal) {
        return repository.findFirstByAnimalTypeOrderByCreatedAtDescIdDesc(animal)
                .orElseThrow(() -> new PictureNotFoundException(
                        "No " + animal.name().toLowerCase() + " pictures stored yet"));
    }

    public Picture findById(long id) {
        return repository.findById(id)
                .orElseThrow(() -> new PictureNotFoundException("Picture " + id + " not found"));
    }

    private List<FetchedPicture> fetchInParallel(AnimalType animal, int count) {
        // One virtual thread per picture: total time is the slowest download, not the sum of all of them
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<FetchedPicture>> futures = IntStream.range(0, count)
                    .mapToObj(i -> executor.submit(() -> fetcher.fetch(animal)))
                    .toList();

            List<FetchedPicture> results = new ArrayList<>(count);
            for (Future<FetchedPicture> future : futures) {
                try {
                    results.add(future.get());
                } catch (ExecutionException e) {
                    // All or nothing: stop the remaining downloads and report the failure
                    futures.forEach(f -> f.cancel(true));
                    throw unwrap(e);
                } catch (InterruptedException e) {
                    futures.forEach(f -> f.cancel(true));
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("Interrupted while fetching pictures", e);
                }
            }
            return results;
        }
    }

    private static RuntimeException unwrap(ExecutionException e) {
        return e.getCause() instanceof RuntimeException runtime
                ? runtime
                : new IllegalStateException(e.getCause());
    }
}
