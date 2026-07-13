package com.nxin.framework.converter.kettle.job;

import com.nxin.framework.converter.kettle.ConvertFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class JobConvertStrategyFactory extends ConvertFactory {

    public static final String EDGE_CODE = "__JOB_HOP__";

    private final Map<String, JobConvertStrategy> strategies = new ConcurrentHashMap<>();

    public JobConvertStrategyFactory(List<JobConvertStrategy> strategies) {
        for (JobConvertStrategy strategy : strategies) {
            register(strategy);
        }
    }

    public JobConvertStrategy getStrategy(String code) {
        JobConvertStrategy strategy = strategies.get(normalize(code));
        if (strategy == null) {
            throw new UnsupportedJobComponentException(code);
        }
        return strategy;
    }

    public Map<String, JobConvertStrategy> getStrategies() {
        return strategies;
    }

    private void register(JobConvertStrategy strategy) {
        String code = strategy.getCode();
        if (code == null || code.trim().isEmpty()) {
            throw new IllegalArgumentException("Job strategy code must not be blank");
        }
        strategies.put(normalize(code), strategy);
    }

    private String normalize(String code) {
        return code == null ? "" : code.toLowerCase(Locale.ROOT);
    }
}
