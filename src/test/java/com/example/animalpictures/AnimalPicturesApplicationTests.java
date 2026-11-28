package com.example.animalpictures;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class AnimalPicturesApplicationTests {

	@Test
	void contextLoads() {
		// Also proves the Flyway schema matches the JPA mapping (ddl-auto=validate)
	}

}
