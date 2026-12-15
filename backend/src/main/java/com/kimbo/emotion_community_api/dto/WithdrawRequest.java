package com.kimbo.emotion_community_api.dto;

public record WithdrawRequest(String currentPassword, Boolean confirmed) {
}