package com.kimbo.emotion_community_api.support;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.URI;

import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PutObjectPresignRequest;

public final class S3PresignTestSupport {

	private S3PresignTestSupport() {
	}

	public static void stubListPublicPresign(S3Presigner s3Presigner) throws Exception {
		PresignedGetObjectRequest getPresigned = mock(PresignedGetObjectRequest.class);
		when(getPresigned.url()).thenReturn(URI.create("https://example.com/view").toURL());
		when(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(getPresigned);
		PresignedPutObjectRequest putPresigned = mock(PresignedPutObjectRequest.class);
		when(putPresigned.url()).thenReturn(URI.create("https://example.com/upload").toURL());
		when(s3Presigner.presignPutObject(any(PutObjectPresignRequest.class))).thenReturn(putPresigned);
	}
}