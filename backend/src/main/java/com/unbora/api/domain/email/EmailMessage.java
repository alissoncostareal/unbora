package com.unbora.api.domain.email;

public record EmailMessage(String to, String subject, String html) {
}
