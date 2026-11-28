package com.example.animalpictures.source;

/** One external API that can deliver a random picture. */
public interface PictureSource {

    String name();

    /**
     * @throws PictureSourceException if the source is down, too slow or returns something that is not a usable image
     */
    FetchedPicture fetch();
}
