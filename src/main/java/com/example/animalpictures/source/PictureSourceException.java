package com.example.animalpictures.source;

public class PictureSourceException extends RuntimeException {

    public PictureSourceException(String message) {
        super(message);
    }

    public PictureSourceException(String message, Throwable cause) {
        super(message, cause);
    }
}
