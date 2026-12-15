package com.tagsflow.backend;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ToolchainBaselineTest {

    @Mock
    private Supplier<String> sampleCollaborator;

    @Test
    void runsJunit6AssertJAndMockitoOnJava17() {
        when(sampleCollaborator.get()).thenReturn("tagsflow-foundation");

        String result = sampleCollaborator.get();

        assertThat(Runtime.version().feature()).isEqualTo(17);
        assertThat(result).isEqualTo("tagsflow-foundation");
        verify(sampleCollaborator).get();
    }
}
