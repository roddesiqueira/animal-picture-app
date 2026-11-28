package com.example.animalpictures.source;

import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.URI;

/** Downloads an image and rejects anything that is not one (error pages, videos, oversized files). */
public class ImageDownloader {

    private final RestClient restClient;
    private final long maxBytes;

    public ImageDownloader(RestClient restClient, long maxBytes) {
        this.restClient = restClient;
        this.maxBytes = maxBytes;
    }

    public FetchedPicture download(String sourceName, String url) {
        try {
            return restClient.get()
                    .uri(URI.create(url))
                    .exchange((request, response) -> {
                        if (!response.getStatusCode().is2xxSuccessful()) {
                            throw new PictureSourceException("HTTP " + response.getStatusCode().value());
                        }

                        MediaType type = response.getHeaders().getContentType();
                        if (type == null || !"image".equals(type.getType())) {
                            throw new PictureSourceException("not an image (Content-Type: " + type + ")");
                        }

                        if (response.getHeaders().getContentLength() > maxBytes) {
                            throw tooLarge();
                        }
                        // Read at most one byte over the limit, so a missing or wrong Content-Length
                        // can't make us load a huge body into memory
                        byte[] data = response.getBody().readNBytes((int) Math.min(maxBytes + 1, Integer.MAX_VALUE));
                        if (data.length > maxBytes) {
                            throw tooLarge();
                        }
                        if (data.length == 0) {
                            throw new PictureSourceException("empty response");
                        }

                        String contentType = new MediaType(type.getType(), type.getSubtype()).toString();
                        return new FetchedPicture(data, contentType, sourceName, url);
                    });
        } catch (RestClientException e) {
            // Connection refused, DNS failure, timeout...
            throw new PictureSourceException("request failed: " + e.getMostSpecificCause().getMessage(), e);
        }
    }

    private PictureSourceException tooLarge() {
        return new PictureSourceException("image larger than " + maxBytes + " bytes");
    }
}
