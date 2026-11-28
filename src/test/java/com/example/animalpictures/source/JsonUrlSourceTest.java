package com.example.animalpictures.source;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class JsonUrlSourceTest {

    private static final String API = "https://api.example.test/random";
    private static final String IMAGE = "https://images.example.test/cat.jpg";
    private static final byte[] JPEG = {1, 2, 3};

    private MockRestServiceServer server;
    private RestClient restClient;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        restClient = builder.build();
    }

    @Test
    void readsImageUrlFromJsonObject() {
        // dog.ceo style
        server.expect(requestTo(API)).andRespond(withSuccess(
                "{\"message\": \"" + IMAGE + "\", \"status\": \"success\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(IMAGE)).andRespond(withSuccess(JPEG, MediaType.IMAGE_JPEG));

        FetchedPicture picture = source("message").fetch();

        assertThat(picture.sourceUrl()).isEqualTo(IMAGE);
        assertThat(picture.data()).isEqualTo(JPEG);
    }

    @Test
    void readsImageUrlFromFirstElementOfJsonList() {
        // The Cat API style
        server.expect(requestTo(API)).andRespond(withSuccess(
                "[{\"id\": \"abc\", \"url\": \"" + IMAGE + "\", \"width\": 800, \"height\": 600}]",
                MediaType.APPLICATION_JSON));
        server.expect(requestTo(IMAGE)).andRespond(withSuccess(JPEG, MediaType.IMAGE_JPEG));

        assertThat(source("url").fetch().sourceUrl()).isEqualTo(IMAGE);
    }

    @Test
    void failsWhenTheFieldIsMissing() {
        server.expect(requestTo(API)).andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> source("url").fetch())
                .isInstanceOf(PictureSourceException.class)
                .hasMessage("no image URL in JSON field 'url'");
    }

    private JsonUrlSource source(String jsonField) {
        return new JsonUrlSource("test-api", API, jsonField, restClient, new ImageDownloader(restClient, 1_000));
    }
}
