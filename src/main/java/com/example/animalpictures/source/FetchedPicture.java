package com.example.animalpictures.source;

/** A downloaded image, not yet stored. */
public record FetchedPicture(byte[] data, String contentType, String sourceName, String sourceUrl) {
}
