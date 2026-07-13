package com.nxin.framework.converter.kettle.transform;

import com.nxin.framework.converter.kettle.ConvertFactory;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class TransformConvertStrategyFactory extends ConvertFactory {

    public static final String EDGE_CODE = "__TRANS_HOP__";

    private static final ThreadLocal<Set<TransformConvertStrategy>> callbackStrategies = ThreadLocal.withInitial(HashSet::new);

    private final Map<String, TransformConvertStrategy> strategies = new ConcurrentHashMap<>();

    public TransformConvertStrategyFactory(List<TransformConvertStrategy> strategies) {
        for (TransformConvertStrategy strategy : strategies) {
            register(strategy);
        }
    }

    public TransformConvertStrategy getStrategy(String code) {
        TransformConvertStrategy strategy = strategies.get(normalize(code));
        if (strategy == null) {
            throw new UnsupportedKettleComponentException(code);
        }
        return strategy;
    }

    public Set<TransformConvertStrategy> getCallbackStrategies() {
        return callbackStrategies.get();
    }

    public void destroyCallbackStrategies() {
        for (TransformConvertStrategy strategy : callbackStrategies.get()) {
            if (strategy instanceof AbstractTransformConvertStrategy) {
                ((AbstractTransformConvertStrategy) strategy).clearCallbackMap();
                ((AbstractTransformConvertStrategy) strategy).clearAttachments();
            }
        }
        callbackStrategies.remove();
    }

    public static void addCallbackStrategy(TransformConvertStrategy strategy) {
        callbackStrategies.get().add(strategy);
    }

    private void register(TransformConvertStrategy strategy) {
        String code = strategy.getCode();
        if (code == null || code.trim().isEmpty()) {
            throw new IllegalArgumentException("Transform strategy code must not be blank");
        }
        strategies.put(normalize(code), strategy);
    }

    private String normalize(String code) {
        return code == null ? "" : code.toLowerCase(Locale.ROOT);
    }
}
