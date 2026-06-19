package com.pms.onboarding.service.impl;

import com.pms.onboarding.service.OnboardingIdGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class OnboardingIdGeneratorImpl implements OnboardingIdGenerator {

    private static final Logger log = LoggerFactory.getLogger(OnboardingIdGeneratorImpl.class);

    private final String prefix;

    public OnboardingIdGeneratorImpl(@Value("${pms.onboarding.id-prefix:ONB-}") String prefix) {
        this.prefix = prefix;
        log.info("Initialized with prefix={}", prefix);
    }

    @Override
    public String generate(long sequence) {
        String code = prefix + String.format("%04d", sequence);
        log.debug("Generated onboarding code: {}", code);
        return code;
    }
}
