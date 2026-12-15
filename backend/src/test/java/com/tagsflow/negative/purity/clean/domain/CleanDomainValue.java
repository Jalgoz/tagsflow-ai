package com.tagsflow.negative.purity.clean.domain;

import java.time.Instant;
import java.util.UUID;

public record CleanDomainValue(UUID id, Instant createdAt, String label) {
}
