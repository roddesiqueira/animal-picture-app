package com.example.animalpictures.source;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.URI;
import java.util.Map;

/**
 * A source that answers with JSON containing the image URL, e.g. dog.ceo:
 * {"message": "https://images.dog.ceo/...jpg", "status": "success"}
 */
public class JsonUrlSource implements PictureSource {

    private final String name;
    private final String url;
    private final String jsonField;
    private final RestClient restClient;
    private final ImageDownloader downloader;

    public JsonUrlSource(String name, String url, String jsonField, RestClient restClient, ImageDownloader downloader) {
        this.name = name;
        this.url = url;
        this.jsonField = jsonField;
        this.restClient = restClient;
        this.downloader = downloader;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public FetchedPicture fetch() {
        Map<String, Object> json;
        try {
            json = restClient.get()
                    .uri(URI.create(url))
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {
                    });
        } catch (RestClientException e) {
            throw new PictureSourceException("metadata request failed: " + e.getMostSpecificCause().getMessage(), e);
        }

        Object imageUrl = json == null ? null : json.get(jsonField);
        if (!(imageUrl instanceof String value) || value.isBlank()) {
            throw new PictureSourceException("no image URL in JSON field '" + jsonField + "'");
        }
        return downloader.download(name, value);
    }
}
