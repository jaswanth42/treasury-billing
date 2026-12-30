package com.treasury.billing.error;

public record ApiError(int status, String error, String message) {
}
