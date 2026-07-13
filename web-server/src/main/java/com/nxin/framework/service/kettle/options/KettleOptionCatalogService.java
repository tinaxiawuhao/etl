package com.nxin.framework.service.kettle.options;

import com.nxin.framework.dto.kettle.KettleOptionItem;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class KettleOptionCatalogService {
    private final List<KettleOptionProvider> providers;
    private volatile Map<String, List<KettleOptionItem>> catalog;

    public KettleOptionCatalogService(List<KettleOptionProvider> providers) {
        LinkedHashMap<String, KettleOptionProvider> registry = new LinkedHashMap<>();
        for (KettleOptionProvider provider : providers) {
            KettleOptionProvider duplicate = registry.putIfAbsent(provider.key(), provider);
            if (duplicate != null) {
                throw new IllegalStateException(
                        "Duplicate Kettle option provider key: " + provider.key()
                );
            }
        }
        this.providers = List.copyOf(registry.values());
    }

    public Map<String, List<KettleOptionItem>> catalog() {
        Map<String, List<KettleOptionItem>> current = catalog;
        if (current != null) {
            return current;
        }
        synchronized (this) {
            if (catalog == null) {
                LinkedHashMap<String, List<KettleOptionItem>> loaded =
                        new LinkedHashMap<>();
                for (KettleOptionProvider provider : providers) {
                    List<KettleOptionItem> options = provider.options();
                    if (options == null) {
                        throw new IllegalStateException(
                                "Kettle option provider returned null: " + provider.key()
                        );
                    }
                    loaded.put(provider.key(), List.copyOf(options));
                }
                catalog = Collections.unmodifiableMap(loaded);
            }
            return catalog;
        }
    }
}
