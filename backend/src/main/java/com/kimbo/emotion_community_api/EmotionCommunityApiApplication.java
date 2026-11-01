package com.kimbo.emotion_community_api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import com.kimbo.emotion_community_api.support.DevDatabasePasswordGuard;

@SpringBootApplication
public class EmotionCommunityApiApplication {

	public static void main(String[] args) {
		DevDatabasePasswordGuard.requireForServerProcessStartup();
		SpringApplication.run(EmotionCommunityApiApplication.class, args);
	}

}
