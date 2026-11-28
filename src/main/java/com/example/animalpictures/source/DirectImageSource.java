package com.example.animalpictures.source;

import java.util.concurrent.ThreadLocalRandom;

/** A source whose URL returns the image itself, e.g. placebear.com or cataas.com. */
public class DirectImageSource implements PictureSource {

    // placebear (like placekitten and place.dog) picks the picture from the requested size:
    // the same URL always returns the same image and query parameters are ignored.
    // A fixed width plus a slightly random height gives varied pictures while keeping them
    // practically the same size. placebear's catalogue is small: this range reaches 12 photos.
    static final int WIDTH = 400;
    static final int MIN_HEIGHT = 300;
    static final int MAX_HEIGHT = 330;

    private final String name;
    private final String urlTemplate;
    private final ImageDownloader downloader;

    public DirectImageSource(String name, String urlTemplate, ImageDownloader downloader) {
        this.name = name;
        this.urlTemplate = urlTemplate;
        this.downloader = downloader;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public FetchedPicture fetch() {
        int height = ThreadLocalRandom.current().nextInt(MIN_HEIGHT, MAX_HEIGHT + 1);
        String url = urlTemplate
                .replace("{width}", String.valueOf(WIDTH))
                .replace("{height}", String.valueOf(height));
        return downloader.download(name, url);
    }
}
