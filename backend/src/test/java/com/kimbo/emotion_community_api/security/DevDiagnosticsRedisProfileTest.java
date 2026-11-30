package com.kimbo.emotion_community_api.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "server.port=0")
@AutoConfigureMockMvc
@ActiveProfiles("redis")
class DevDiagnosticsRedisProfileTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void emotionInferenceCallCountHiddenOnRedisProfileWithoutE2e() throws Exception {
		mockMvc.perform(get("/api/dev/emotion-inference-call-count"))
				.andExpect(status().isNotFound());
	}
}