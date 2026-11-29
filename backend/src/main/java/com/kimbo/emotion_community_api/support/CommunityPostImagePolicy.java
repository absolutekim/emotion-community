package com.kimbo.emotion_community_api.support;

import java.util.Locale;
import java.util.Set;

public final class CommunityPostImagePolicy {

	public static final Set<String> ALLOWED_CONTENT_TYPES = Set.of("image/jpeg", "image/png");

	private CommunityPostImagePolicy() {
	}

	public static boolean isAllowedContentType(String contentType) {
		if (contentType == null) {
			return false;
		}
		return ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase(Locale.ROOT));
	}

	public static String fileExtensionForContentType(String contentType) {
		return switch (contentType.toLowerCase(Locale.ROOT)) {
			case "image/jpeg" -> "jpg";
			case "image/png" -> "png";
			default -> throw new IllegalArgumentException("Unsupported content type");
		};
	}

	public static boolean matchesMagicBytes(String contentType, byte[] firstBytes) {
		if (firstBytes == null || firstBytes.length < 4) {
			return false;
		}
		return switch (contentType.toLowerCase(Locale.ROOT)) {
			case "image/jpeg" -> firstBytes[0] == (byte) 0xFF && firstBytes[1] == (byte) 0xD8;
			case "image/png" -> firstBytes[0] == (byte) 0x89 && firstBytes[1] == (byte) 0x50
					&& firstBytes[2] == (byte) 0x4E && firstBytes[3] == (byte) 0x47;
			default -> false;
		};
	}
}