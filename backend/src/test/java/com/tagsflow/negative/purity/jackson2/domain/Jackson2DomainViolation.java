package com.tagsflow.negative.purity.jackson2.domain;

import com.fasterxml.jackson.annotation.JsonProperty;

public class Jackson2DomainViolation {

    @JsonProperty("forbidden")
    private String value;
}
