package com.kimbo.emotion_community_api.service;

import jakarta.servlet.http.HttpSession;

public record UserWithdrawnEvent(String principalName, HttpSession currentServletSession) {
}