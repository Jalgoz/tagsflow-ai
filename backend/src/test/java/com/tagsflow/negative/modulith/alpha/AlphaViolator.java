package com.tagsflow.negative.modulith.alpha;

import com.tagsflow.negative.modulith.beta.adapter.out.BetaInternalAdapter;

public class AlphaViolator {

    private final BetaInternalAdapter forbiddenDependency;

    public AlphaViolator(BetaInternalAdapter forbiddenDependency) {
        this.forbiddenDependency = forbiddenDependency;
    }

    public String invokeForbidden() {
        return forbiddenDependency.internalValue();
    }
}
