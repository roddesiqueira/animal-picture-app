package com.example.animalpictures;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restclient.test.autoconfigure.AutoConfigureMockRestServiceServer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Full flow through the real application context and H2 database.
 * Only the external picture APIs are simulated, so the build never depends on the internet.
 */
@SpringBootTest
@AutoConfigureMockMvc
@AutoConfigureMockRestServiceServer
@ActiveProfiles("test")
class AnimalPicturesIntegrationTest {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x01, 0x02};

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MockRestServiceServer externalApis;

    @BeforeEach
    void resetExternalApis() {
        externalApis.reset();
    }

    @AfterEach
    void allExpectedExternalCallsWereMade() {
        externalApis.verify();
    }

    @Test
    void storesPicturesAndServesTheLatestOne() throws Exception {
        externalApis.expect(ExpectedCount.times(3), requestTo(startsWith("https://placebear.com/400/")))
                .andRespond(withSuccess(JPEG, MediaType.IMAGE_JPEG));

        String created = mockMvc.perform(post("/api/animals/bear/pictures").param("count", "3"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.length()").value(3))
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(created, "$[*].id");
        int lastId = ids.get(2);

        mockMvc.perform(get("/api/animals/bear/pictures/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(lastId))
                .andExpect(jsonPath("$.source").value("placebear"))
                .andExpect(jsonPath("$.imageUrl").value("/api/pictures/" + lastId + "/image"));

        mockMvc.perform(get("/api/pictures/" + lastId + "/image"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                // ids are reused across databases, so browsers must never serve a cached copy
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(content().bytes(JPEG));

        mockMvc.perform(get("/api/animals/bear/pictures/latest/image"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(content().bytes(JPEG));
    }

    @Test
    void latestIsKeptPerAnimalAndMovesWithEveryNewPicture() throws Exception {
        externalApis.expect(requestTo(startsWith("https://placebear.com/")))
                .andRespond(withSuccess(JPEG, MediaType.IMAGE_JPEG));
        externalApis.expect(requestTo(startsWith("https://place.dog/")))
                .andRespond(withSuccess(JPEG, MediaType.IMAGE_JPEG));
        externalApis.expect(requestTo(startsWith("https://placebear.com/")))
                .andRespond(withSuccess(JPEG, MediaType.IMAGE_JPEG));

        int firstBear = fetchOne("bear");
        int dog = fetchOne("dog");

        // A newer dog picture does not replace the latest bear
        mockMvc.perform(get("/api/animals/bear/pictures/latest"))
                .andExpect(jsonPath("$.id").value(firstBear))
                .andExpect(jsonPath("$.animal").value("bear"));
        mockMvc.perform(get("/api/animals/dog/pictures/latest"))
                .andExpect(jsonPath("$.id").value(dog))
                .andExpect(jsonPath("$.animal").value("dog"));

        int secondBear = fetchOne("bear");

        mockMvc.perform(get("/api/animals/bear/pictures/latest"))
                .andExpect(jsonPath("$.id").value(secondBear));
        mockMvc.perform(get("/api/animals/dog/pictures/latest"))
                .andExpect(jsonPath("$.id").value(dog));
    }

    @Test
    void fallsBackToTheNextSourceWhenThePrimaryIsDown() throws Exception {
        // place.dog is down -> dog.ceo answers with JSON -> the image is downloaded from the URL in it
        externalApis.expect(requestTo(startsWith("https://place.dog/")))
                .andRespond(withStatus(HttpStatusCode.valueOf(530)));
        externalApis.expect(requestTo("https://dog.ceo/api/breeds/image/random"))
                .andRespond(withSuccess("""
                        {"message": "https://images.dog.ceo/breeds/husky/n02110185_1469.jpg", "status": "success"}
                        """, MediaType.APPLICATION_JSON));
        externalApis.expect(requestTo("https://images.dog.ceo/breeds/husky/n02110185_1469.jpg"))
                .andRespond(withSuccess(JPEG, MediaType.IMAGE_JPEG));

        mockMvc.perform(post("/api/animals/dog/pictures"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].source").value("dog.ceo"))
                .andExpect(jsonPath("$[0].sourceUrl").value("https://images.dog.ceo/breeds/husky/n02110185_1469.jpg"));
    }

    /** Fetches and stores one picture and returns its id. */
    private int fetchOne(String animal) throws Exception {
        String created = mockMvc.perform(post("/api/animals/" + animal + "/pictures"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(created, "$[0].id");
    }
}
