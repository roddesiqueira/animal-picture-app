package com.example.animalpictures.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "picture")
public class Picture {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "animal_type", nullable = false, length = 10)
    private AnimalType animalType;

    @Column(name = "image_data", nullable = false)
    private byte[] imageData;

    @Column(name = "content_type", nullable = false, length = 100)
    private String contentType;

    /** Name of the API that served the picture, e.g. "placebear" or "cataas". */
    @Column(name = "source", nullable = false, length = 50)
    private String source;

    /** Exact URL the bytes were downloaded from, kept for traceability. */
    @Column(name = "source_url", nullable = false, length = 2048)
    private String sourceUrl;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Picture() {
        // required by JPA
    }

    public Picture(AnimalType animalType, byte[] imageData, String contentType, String source, String sourceUrl) {
        this.animalType = animalType;
        this.imageData = imageData;
        this.contentType = contentType;
        this.source = source;
        this.sourceUrl = sourceUrl;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public AnimalType getAnimalType() {
        return animalType;
    }

    public byte[] getImageData() {
        return imageData;
    }

    public String getContentType() {
        return contentType;
    }

    public String getSource() {
        return source;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
