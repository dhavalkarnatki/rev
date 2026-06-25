package com.pms.selfservice.service.connectivity;

import com.pms.selfservice.domain.enums.ConnectivityMethod;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Registry that auto-collects all {@link ConnectivityTester} beans and routes test calls
 * to the correct implementation by {@link ConnectivityMethod}.
 */
@Component
public class ConnectivityTesterRegistry {

    private final Map<ConnectivityMethod, ConnectivityTester> testers;

    public ConnectivityTesterRegistry(List<ConnectivityTester> testers) {
        this.testers = testers.stream()
            .collect(Collectors.toMap(ConnectivityTester::getSupportedMethod, Function.identity()));
    }

    public ConnectivityTester getFor(ConnectivityMethod method) {
        ConnectivityTester tester = testers.get(method);
        if (tester == null) {
            throw new IllegalArgumentException("No ConnectivityTester registered for method: " + method);
        }
        return tester;
    }

    public boolean supports(ConnectivityMethod method) {
        return testers.containsKey(method);
    }
}

