package com.kimbo.emotion_community_api.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.kimbo.emotion_community_api.dao.UserRepository;
import com.kimbo.emotion_community_api.entity.User;

@SpringBootTest
@Transactional
class AppUserDetailsSerializationTest {

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void serializedSessionPrincipalOmitsPasswordHashMaterial() throws Exception {
		String knownHash = passwordEncoder.encode("password12");
		User user = userRepository.save(new User("serial_user_a", knownHash));
		AppUserDetails details = new AppUserDetails(user);
		assertThat(details.getPassword()).startsWith("$2");

		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (ObjectOutputStream oos = new ObjectOutputStream(out)) {
			oos.writeObject(details);
		}
		byte[] bytes = out.toByteArray();
		String raw = new String(bytes);
		assertThat(raw).doesNotContain("$2a$");
		assertThat(raw).doesNotContain("$2b$");
		assertThat(raw).doesNotContain(knownHash);

		AppUserDetails restored;
		try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
			restored = (AppUserDetails) ois.readObject();
		}
		assertThat(restored.getPassword()).isEmpty();
		assertThat(restored.getUsername()).isEqualTo("serial_user_a");
		assertThat(restored.getUser().getId()).isEqualTo(user.getId());
	}
}