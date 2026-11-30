package me.mykindos.betterpvp.core.framework.agones;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the client sends the sidecar for each call. Each call is waited for, so no timing decides the result. */
@DisplayName("The Agones client")
class AgonesSdkTest {

    private FakeSidecar sidecar;
    private AgonesSdk sdk;

    @BeforeEach
    void setUp() throws Exception {
        sidecar = new FakeSidecar();
        // A loaded test machine can take seconds over a cold first call, and only a call that never arrives should fail
        sdk = AgonesSdk.at(sidecar.base(), Duration.ofSeconds(30));
    }

    @AfterEach
    void tearDown() {
        sidecar.close();
    }

    @Test
    @DisplayName("sends each lifecycle call to its sidecar path")
    void lifecycleCalls() {
        assertTrue(sdk.ready().join());
        assertTrue(sdk.health().join());
        assertTrue(sdk.shutdown().join());
        assertEquals(List.of("POST /ready {}", "POST /health {}", "POST /shutdown {}"), sidecar.take());
    }

    @Test
    @DisplayName("sends labels and counters with their values")
    void labelsAndCounters() {
        assertTrue(sdk.setLabel("role", "camp").join());
        assertTrue(sdk.setCounter("camp-slots", 2, 10).join());
        assertEquals(List.of("PUT /metadata/label {\"key\":\"role\",\"value\":\"camp\"}",
                "PATCH /v1beta1/counters/camp-slots {\"count\":\"2\",\"capacity\":\"10\"}"), sidecar.take());
    }
}
