package com.kimbo.emotion_community_api.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
@EnableConfigurationProperties(CommunityPostImageProperties.class)
public class AwsS3Configuration {

	@Bean
	S3Client communityPostImageS3Client(CommunityPostImageProperties properties) {
		return S3Client.builder()
				.region(Region.of(properties.region()))
				.credentialsProvider(DefaultCredentialsProvider.create())
				.build();
	}

	@Bean
	S3Presigner communityPostImageS3Presigner(CommunityPostImageProperties properties) {
		return S3Presigner.builder()
				.region(Region.of(properties.region()))
				.credentialsProvider(DefaultCredentialsProvider.create())
				.build();
	}
}