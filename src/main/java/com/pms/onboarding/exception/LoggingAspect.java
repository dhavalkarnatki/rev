package com.pms.onboarding.exception;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class LoggingAspect {

    @Around("execution(* com.pms.onboarding.service..*(..))")
    public Object logServiceMethods(ProceedingJoinPoint joinPoint) throws Throwable {
        Logger logger = LoggerFactory.getLogger(joinPoint.getTarget().getClass());
        String methodName = joinPoint.getSignature().toShortString();
        long start = System.currentTimeMillis();
        logger.debug("Entering {}", methodName);
        try {
            Object result = joinPoint.proceed();
            logger.debug("Exiting {} in {}ms", methodName, System.currentTimeMillis() - start);
            return result;
        } catch (Throwable ex) {
            logger.error("Exception in {} after {}ms: {}", methodName, System.currentTimeMillis() - start, ex.getMessage());
            throw ex;
        }
    }
}
