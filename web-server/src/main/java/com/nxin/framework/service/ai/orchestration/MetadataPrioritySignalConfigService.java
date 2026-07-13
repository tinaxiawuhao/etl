package com.nxin.framework.service.ai.orchestration;

import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

@Service
public class MetadataPrioritySignalConfigService {

    public SignalResolutionReport resolve(MetadataCoverageReport coverageReport, SignalConfig config) {
        SignalConfig effectiveConfig = config == null ? SignalConfig.empty() : config;
        Map<String, MetadataCoveragePrioritizationService.PrioritySignal> signals = new LinkedHashMap<>();
        List<SignalResolution> resolutions = (coverageReport == null ? List.<MetadataCoverageReport.ComponentGap>of() : coverageReport.components())
                .stream()
                .map(gap -> resolve(gap.componentType(), effectiveConfig))
                .peek(resolution -> signals.put(resolution.componentType(), resolution.signal()))
                .toList();
        return new SignalResolutionReport(signals, resolutions);
    }

    public Map<String, MetadataCoveragePrioritizationService.PrioritySignal> resolveSignals(MetadataCoverageReport coverageReport,
                                                                                            SignalConfig config) {
        return resolve(coverageReport, config).signalsByComponentType();
    }

    private SignalResolution resolve(String componentType, SignalConfig config) {
        SignalOverride override = config.overridesByComponentType().get(componentType);
        if (override != null) {
            return new SignalResolution(componentType, "override", override.reason(), override.toSignal());
        }
        for (SignalRule rule : config.rules()) {
            if (matches(rule.componentPattern(), componentType)) {
                return new SignalResolution(componentType, "rule", rule.reason(), rule.toSignal());
            }
        }
        return new SignalResolution(componentType, "default", "默认优先级信号", config.defaultSignal());
    }

    private boolean matches(String pattern, String value) {
        if (pattern == null || pattern.isBlank()) {
            return false;
        }
        try {
            return Pattern.compile(pattern).matcher(value == null ? "" : value).matches();
        } catch (PatternSyntaxException ignored) {
            return pattern.equals(value);
        }
    }

    public record SignalConfig(
            MetadataCoveragePrioritizationService.PrioritySignal defaultSignal,
            List<SignalRule> rules,
            Map<String, SignalOverride> overridesByComponentType
    ) {
        public SignalConfig {
            defaultSignal = defaultSignal == null
                    ? new MetadataCoveragePrioritizationService.PrioritySignal(3, 3, 3)
                    : defaultSignal;
            rules = rules == null ? List.of() : List.copyOf(rules);
            overridesByComponentType = overridesByComponentType == null
                    ? Map.of()
                    : Map.copyOf(new LinkedHashMap<>(overridesByComponentType));
        }

        private static SignalConfig empty() {
            return new SignalConfig(new MetadataCoveragePrioritizationService.PrioritySignal(3, 3, 3), List.of(), Map.of());
        }
    }

    public record SignalRule(
            String componentPattern,
            int businessRisk,
            int frontendFormMaturity,
            int metadataEffort,
            String reason
    ) {
        public SignalRule {
            componentPattern = componentPattern == null ? "" : componentPattern;
            reason = reason == null ? "" : reason;
        }

        private MetadataCoveragePrioritizationService.PrioritySignal toSignal() {
            return new MetadataCoveragePrioritizationService.PrioritySignal(businessRisk, frontendFormMaturity, metadataEffort);
        }
    }

    public record SignalOverride(
            int businessRisk,
            int frontendFormMaturity,
            int metadataEffort,
            String reason
    ) {
        public SignalOverride {
            reason = reason == null ? "" : reason;
        }

        private MetadataCoveragePrioritizationService.PrioritySignal toSignal() {
            return new MetadataCoveragePrioritizationService.PrioritySignal(businessRisk, frontendFormMaturity, metadataEffort);
        }
    }

    public record SignalResolutionReport(
            Map<String, MetadataCoveragePrioritizationService.PrioritySignal> signalsByComponentType,
            List<SignalResolution> resolutions
    ) {
        public SignalResolutionReport {
            signalsByComponentType = signalsByComponentType == null
                    ? Map.of()
                    : Map.copyOf(new LinkedHashMap<>(signalsByComponentType));
            resolutions = resolutions == null ? List.of() : List.copyOf(resolutions);
        }
    }

    public record SignalResolution(
            String componentType,
            String source,
            String reason,
            MetadataCoveragePrioritizationService.PrioritySignal signal
    ) {
        public SignalResolution {
            componentType = componentType == null || componentType.isBlank() ? "UNKNOWN_COMPONENT" : componentType;
            source = source == null ? "" : source;
            reason = reason == null ? "" : reason;
            signal = signal == null ? new MetadataCoveragePrioritizationService.PrioritySignal(3, 3, 3) : signal;
        }
    }
}
