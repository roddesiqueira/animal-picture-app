package com.example.animalpictures.web;

import com.example.animalpictures.domain.AnimalType;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/** Lets clients use "cat", "Cat" or "CAT" in URLs. */
@Component
class StringToAnimalTypeConverter implements Converter<String, AnimalType> {

    @Override
    public AnimalType convert(String source) {
        return AnimalType.fromString(source);
    }
}
