package com.example.animalpictures.web;

import com.example.animalpictures.domain.AnimalType;
import com.example.animalpictures.domain.Picture;
import com.example.animalpictures.service.AllSourcesFailedException;
import com.example.animalpictures.service.PictureNotFoundException;
import com.example.animalpictures.service.PictureService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PictureController.class)
class PictureControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PictureService pictureService;

    @Test
    void fetchAndSaveReturnsCreatedPictures() throws Exception {
        when(pictureService.fetchAndSave(AnimalType.BEAR, 2)).thenReturn(List.of(picture(7), picture(8)));

        mockMvc.perform(post("/api/animals/bear/pictures").param("count", "2"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].animal").value("bear"))
                .andExpect(jsonPath("$[0].source").value("placebear"))
                .andExpect(jsonPath("$[0].sourceUrl").value("https://placebear.com/400/310"))
                .andExpect(jsonPath("$[0].contentType").value("image/jpeg"))
                .andExpect(jsonPath("$[0].createdAt").exists())
                .andExpect(jsonPath("$[0].imageUrl").value("/api/pictures/7/image"));
    }

    @Test
    void unknownAnimalReturns400() throws Exception {
        mockMvc.perform(post("/api/animals/unicorn/pictures"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Unknown animal 'unicorn'. Supported values: cat, dog, bear"));
        verifyNoInteractions(pictureService);
    }

    @Test
    void countBelowLimitReturns400() throws Exception {
        mockMvc.perform(post("/api/animals/cat/pictures").param("count", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("count: must be at least 1"));
        verifyNoInteractions(pictureService);
    }

    @Test
    void countAboveLimitReturns400() throws Exception {
        mockMvc.perform(post("/api/animals/cat/pictures").param("count", "6"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("count: must be at most 5"));
        verifyNoInteractions(pictureService);
    }

    @Test
    void latestWithoutPicturesReturns404() throws Exception {
        when(pictureService.findLatest(AnimalType.DOG))
                .thenThrow(new PictureNotFoundException("No dog pictures stored yet"));

        mockMvc.perform(get("/api/animals/dog/pictures/latest"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("No dog pictures stored yet"));
    }

    @Test
    void latestImageReturnsTheImageItself() throws Exception {
        when(pictureService.findLatest(AnimalType.BEAR)).thenReturn(picture(7));

        mockMvc.perform(get("/api/animals/bear/pictures/latest/image"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andExpect(content().bytes(new byte[]{1, 2, 3}));
    }

    @Test
    void allSourcesDownReturns502() throws Exception {
        when(pictureService.fetchAndSave(AnimalType.CAT, 1))
                .thenThrow(new AllSourcesFailedException(AnimalType.CAT,
                        List.of("placekitten -> HTTP 521", "cataas -> request failed: timed out")));

        mockMvc.perform(post("/api/animals/cat/pictures"))
                .andExpect(status().isBadGateway())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Picture sources unavailable"))
                .andExpect(jsonPath("$.detail").value(
                        "All picture sources failed for cat: placekitten -> HTTP 521; cataas -> request failed: timed out"));
    }

    private static Picture picture(long id) {
        Picture picture = new Picture(AnimalType.BEAR, new byte[]{1, 2, 3}, "image/jpeg",
                "placebear", "https://placebear.com/400/310");
        ReflectionTestUtils.setField(picture, "id", id);
        return picture;
    }
}
