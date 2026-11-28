package com.example.animalpictures.web;

import com.example.animalpictures.domain.AnimalType;
import com.example.animalpictures.domain.Picture;
import com.example.animalpictures.service.PictureService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class PictureController {

    static final int MAX_PICTURES_PER_REQUEST = 5;

    private final PictureService pictureService;

    public PictureController(PictureService pictureService) {
        this.pictureService = pictureService;
    }

    @Operation(summary = "Fetch random pictures of an animal and store them",
            description = "All or nothing: if any picture can't be fetched from any source, nothing is stored (502).")
    @PostMapping("/animals/{animal}/pictures")
    @ResponseStatus(HttpStatus.CREATED)
    public List<PictureResponse> fetchAndSave(
            @Parameter(schema = @Schema(allowableValues = {"cat", "dog", "bear"}))
            @PathVariable AnimalType animal,
            // Explicit messages so the API answers in English whatever the server locale is
            @RequestParam(defaultValue = "1")
            @Min(value = 1, message = "must be at least 1")
            @Max(value = MAX_PICTURES_PER_REQUEST, message = "must be at most " + MAX_PICTURES_PER_REQUEST)
            int count) {
        return pictureService.fetchAndSave(animal, count).stream()
                .map(PictureResponse::from)
                .toList();
    }

    @Operation(summary = "Get the last stored picture of an animal")
    @GetMapping("/animals/{animal}/pictures/latest")
    public PictureResponse latest(
            @Parameter(schema = @Schema(allowableValues = {"cat", "dog", "bear"}))
            @PathVariable AnimalType animal) {
        return PictureResponse.from(pictureService.findLatest(animal));
    }

    @Operation(summary = "Get the image of the last stored picture of an animal")
    @GetMapping("/animals/{animal}/pictures/latest/image")
    public ResponseEntity<byte[]> latestImage(
            @Parameter(schema = @Schema(allowableValues = {"cat", "dog", "bear"}))
            @PathVariable AnimalType animal) {
        return imageResponse(pictureService.findLatest(animal));
    }

    @Operation(summary = "Get the image of a stored picture")
    @GetMapping("/pictures/{id}/image")
    public ResponseEntity<byte[]> image(@PathVariable long id) {
        return imageResponse(pictureService.findById(id));
    }

    private static ResponseEntity<byte[]> imageResponse(Picture picture) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(picture.getContentType()))
                // Not cacheable: ids restart in every new database (local file vs Docker volume),
                // so the same URL can point to a different picture over time
                .cacheControl(CacheControl.noStore())
                .body(picture.getImageData());
    }
}
