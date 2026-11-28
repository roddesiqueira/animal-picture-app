package com.example.animalpictures;

import com.example.animalpictures.domain.AnimalType;
import com.example.animalpictures.service.FallbackPictureFetcher;
import com.example.animalpictures.source.FetchedPicture;
import com.example.animalpictures.source.PictureSourceException;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.DynamicTest.dynamicTest;

/**
 * Checks against the real external APIs. Excluded from the normal build, which must not depend on
 * third parties; run on demand or on a schedule with {@code ./mvnw verify -Plive}.
 */
@Tag("live")
@SpringBootTest
@ActiveProfiles("test")
class LiveApisTest {

    private static final Logger log = LoggerFactory.getLogger(LiveApisTest.class);

    @Autowired
    private FallbackPictureFetcher fetcher;

    /** The app as a whole: every animal must still be served, through a fallback if needed. */
    @ParameterizedTest(name = "{0} can be fetched")
    @EnumSource(AnimalType.class)
    void everyAnimalCanBeFetched(AnimalType animal) {
        assertIsImage(fetcher.fetch(animal));
    }

    /**
     * Every API on its own, so a source that is down or has changed its response format is noticed
     * even while another source of the same animal still covers for it. A source that is down is
     * reported (WARN line, test marked as skipped) but does not fail the build: only an animal that
     * can't be served at all does, see {@link #everyAnimalCanBeFetched}.
     */
    @TestFactory
    Stream<DynamicTest> everyConfiguredSourceAnswersWithAnImage() {
        return Arrays.stream(AnimalType.values())
                .flatMap(animal -> fetcher.sourcesFor(animal).stream()
                        .map(source -> {
                            String label = animal.name().toLowerCase() + " source " + source.name();
                            return dynamicTest(label, () -> {
                                try {
                                    assertIsImage(source.fetch());
                                } catch (PictureSourceException e) {
                                    // Name the source in the message: Maven only lists dynamic tests by index
                                    String problem = label + " is not working: " + e.getMessage();
                                    log.warn(problem);
                                    Assumptions.abort(problem);
                                }
                            });
                        }));
    }

    private static void assertIsImage(FetchedPicture picture) {
        assertThat(picture.contentType()).startsWith("image/");
        assertThat(picture.data()).isNotEmpty();
    }
}
