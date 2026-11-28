package com.example.animalpictures.source;

import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.URI;
import java.util.List;
import java.util.Map;

/**
 * A source that answers with JSON containing the image URL, either as an object or as a list of objects:
 * <ul>
 *   <li>dog.ceo: {"message": "https://images.dog.ceo/...jpg", "status": "success"}</li>
 *   <li>The Cat API: [{"id": "abc", "url": "https://cdn2.thecatapi.com/images/abc.jpg", ...}]</li>
 * </ul>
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
        Object json;
        try {
            json = restClient.get()
                    .uri(URI.create(url))
                    .retrieve()
                    .body(Object.class);
        } catch (RestClientException e) {
            throw new PictureSourceException("metadata request failed: " + e.getMostSpecificCause().getMessage(), e);
        }

        if (!(imageUrlFrom(json) instanceof String imageUrl) || imageUrl.isBlank()) {
            throw new PictureSourceException("no image URL in JSON field '" + jsonField + "'");
        }
        return downloader.download(name, imageUrl);
    }

    private Object imageUrlFrom(Object json) {
        if (json instanceof List<?> list) {
            json = list.isEmpty() ? null : list.getFirst();
        }
        return json instanceof Map<?, ?> object ? object.get(jsonField) : null;
    }
}
