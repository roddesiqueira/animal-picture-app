package com.example.animalpictures.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PictureRepository extends JpaRepository<Picture, Long> {

    /** Latest stored picture of an animal; the id breaks ties between pictures saved in the same instant. */
    Optional<Picture> findFirstByAnimalTypeOrderByCreatedAtDescIdDesc(AnimalType animalType);
}
