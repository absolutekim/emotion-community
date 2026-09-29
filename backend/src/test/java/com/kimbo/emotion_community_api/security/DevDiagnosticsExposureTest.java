package com.kimbo.emotion_community_api.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
		"spring.profiles.active=",
		"spring.session.store-type=none"
})
@AutoConfigureMockMvc
class DevDiagnosticsExposureTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void emotionInferenceCallCountHiddenWithoutE2eDiagnostics() throws Exception {
		mockMvc.perform(get("/api/dev/emotion-inference-call-count"))
				.andExpect(status().isNotFound());
	}
}