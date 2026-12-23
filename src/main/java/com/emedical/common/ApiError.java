package com.emedical.common;

public record ApiError(String code, String message, Object details) {
}
