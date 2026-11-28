package com.example.animalpictures.web;

import com.example.animalpictures.domain.Picture;

import java.time.Instant;

/** Picture metadata; the image itself is served separately at {@code imageUrl}. */
public record PictureResponse(
        long id,
        String animal,
        String source,
        String sourceUrl,
        String contentType,
        Instant createdAt,
        String imageUrl) {

    static PictureResponse from(Picture picture) {
        return new PictureResponse(
                picture.getId(),
                picture.getAnimalType().name().toLowerCase(),
                picture.getSource(),
                picture.getSourceUrl(),
                picture.getContentType(),
                picture.getCreatedAt(),
                "/api/pictures/" + picture.getId() + "/image");
    }
}
