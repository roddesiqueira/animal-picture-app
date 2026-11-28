package com.example.animalpictures.source;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.SocketTimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ImageDownloaderTest {

    private static final String URL = "https://images.example.test/bear.jpg";
    private static final long MAX_BYTES = 10;

    private MockRestServiceServer server;
    private ImageDownloader downloader;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        downloader = new ImageDownloader(builder.build(), MAX_BYTES);
    }

    @Test
    void downloadsImage() {
        byte[] image = {1, 2, 3, 4};
        server.expect(requestTo(URL)).andRespond(withSuccess(image, MediaType.IMAGE_JPEG));

        FetchedPicture picture = downloader.download("placebear", URL);

        assertThat(picture.data()).isEqualTo(image);
        assertThat(picture.contentType()).isEqualTo("image/jpeg");
        assertThat(picture.sourceName()).isEqualTo("placebear");
        assertThat(picture.sourceUrl()).isEqualTo(URL);
    }

    @Test
    void rejectsServerError() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> downloader.download("placebear", URL))
                .isInstanceOf(PictureSourceException.class)
                .hasMessage("HTTP 503");
    }

    @Test
    void rejectsNetworkFailure() {
        // What a source that is down looks like in practice, e.g. placekitten
        server.expect(requestTo(URL)).andRespond(withException(new SocketTimeoutException("Connect timed out")));

        assertThatThrownBy(() -> downloader.download("placekitten", URL))
                .isInstanceOf(PictureSourceException.class)
                .hasMessage("request failed: Connect timed out");
    }

    @Test
    void rejectsResponseThatIsNotAnImage() {
        server.expect(requestTo(URL)).andRespond(withSuccess("<html>Site down</html>", MediaType.TEXT_HTML));

        assertThatThrownBy(() -> downloader.download("placebear", URL))
                .isInstanceOf(PictureSourceException.class)
                .hasMessageContaining("not an image");
    }

    @Test
    void rejectsImageLargerThanLimit() {
        server.expect(requestTo(URL)).andRespond(withSuccess(new byte[(int) MAX_BYTES + 1], MediaType.IMAGE_JPEG));

        assertThatThrownBy(() -> downloader.download("placebear", URL))
                .isInstanceOf(PictureSourceException.class)
                .hasMessageContaining("larger than");
    }
}
