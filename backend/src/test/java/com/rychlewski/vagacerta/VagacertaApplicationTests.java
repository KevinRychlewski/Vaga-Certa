package com.rychlewski.vagacerta;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest(properties = {
		"DB_URL=jdbc:postgresql://substituido-pelo-testcontainers",
		"DB_USERNAME=substituido-pelo-testcontainers",
		"DB_PASSWORD=substituido-pelo-testcontainers",
		"JWT_SECRET=segredo-apenas-para-testes-com-mais-de-32-bytes"
})
@Import(TestcontainersConfiguration.class)
class VagacertaApplicationTests {

	@Test
	void contextLoads() {
	}

}
