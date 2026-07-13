package com.nxin.framework.service.ai;

import java.util.ArrayList;
import java.util.List;

public final class AiLlmUsageTracker {
    private static final ThreadLocal<MutableUsage> CURRENT = new ThreadLocal<>();
    private static final int PREVIEW_LIMIT = 2000;

    private AiLlmUsageTracker() {
    }

    public static void begin(String requestId, Long sessionId, Long shellId) {
        CURRENT.set(new MutableUsage(requestId, sessionId, shellId));
    }

    public static void recordCall(String purpose, String systemPrompt, String userMessage) {
        MutableUsage usage = CURRENT.get();
        if (usage == null) {
            return;
        }
        usage.callCount++;
        usage.calls.add(new MutableCall(
                usage.callCount,
                purpose == null || purpose.isBlank() ? "unknown" : purpose,
                lengthOf(systemPrompt),
                lengthOf(userMessage),
                preview(systemPrompt),
                preview(userMessage)
        ));
    }

    public static void recordResponse(String response) {
        MutableUsage usage = CURRENT.get();
        if (usage == null || usage.calls.isEmpty()) {
            return;
        }
        usage.calls.get(usage.calls.size() - 1).responsePreview = preview(response);
        usage.calls.get(usage.calls.size() - 1).responseChars = lengthOf(response);
    }

    public static void recordUsage(long inputTokens, long outputTokens, long totalTokens) {
        MutableUsage usage = CURRENT.get();
        if (usage == null) {
            return;
        }
        long safeInputTokens = Math.max(0, inputTokens);
        long safeOutputTokens = Math.max(0, outputTokens);
        long safeTotalTokens = Math.max(0, totalTokens);
        usage.inputTokens += safeInputTokens;
        usage.outputTokens += safeOutputTokens;
        usage.totalTokens += safeTotalTokens;
        if (!usage.calls.isEmpty()) {
            MutableCall call = usage.calls.get(usage.calls.size() - 1);
            call.inputTokens += safeInputTokens;
            call.outputTokens += safeOutputTokens;
            call.totalTokens += safeTotalTokens;
        }
    }

    public static Snapshot finish() {
        MutableUsage usage = CURRENT.get();
        CURRENT.remove();
        if (usage == null) {
            return Snapshot.empty();
        }
        return new Snapshot(
                usage.requestId,
                usage.sessionId,
                usage.shellId,
                usage.callCount,
                usage.inputTokens,
                usage.outputTokens,
                usage.totalTokens,
                usage.calls.stream()
                        .map(MutableCall::snapshot)
                        .toList()
        );
    }

    public record Snapshot(String requestId,
                           Long sessionId,
                           Long shellId,
                           long callCount,
                           long inputTokens,
                           long outputTokens,
                           long totalTokens,
                           List<CallSnapshot> calls) {
        private static Snapshot empty() {
            return new Snapshot(null, null, null, 0, 0, 0, 0, List.of());
        }
    }

    public record CallSnapshot(long index,
                               String purpose,
                               long inputTokens,
                               long outputTokens,
                               long totalTokens,
                               int systemPromptChars,
                               int userMessageChars,
                               int responseChars,
                               String systemPromptPreview,
                               String userMessagePreview,
                               String responsePreview) {
    }

    private static final class MutableUsage {
        private final String requestId;
        private final Long sessionId;
        private final Long shellId;
        private final List<MutableCall> calls = new ArrayList<>();
        private long callCount;
        private long inputTokens;
        private long outputTokens;
        private long totalTokens;

        private MutableUsage(String requestId, Long sessionId, Long shellId) {
            this.requestId = requestId;
            this.sessionId = sessionId;
            this.shellId = shellId;
        }
    }

    private static final class MutableCall {
        private final long index;
        private final String purpose;
        private final int systemPromptChars;
        private final int userMessageChars;
        private final String systemPromptPreview;
        private final String userMessagePreview;
        private long inputTokens;
        private long outputTokens;
        private long totalTokens;
        private int responseChars;
        private String responsePreview;

        private MutableCall(long index,
                            String purpose,
                            int systemPromptChars,
                            int userMessageChars,
                            String systemPromptPreview,
                            String userMessagePreview) {
            this.index = index;
            this.purpose = purpose;
            this.systemPromptChars = systemPromptChars;
            this.userMessageChars = userMessageChars;
            this.systemPromptPreview = systemPromptPreview;
            this.userMessagePreview = userMessagePreview;
            this.responsePreview = "";
        }

        private CallSnapshot snapshot() {
            return new CallSnapshot(
                    index,
                    purpose,
                    inputTokens,
                    outputTokens,
                    totalTokens,
                    systemPromptChars,
                    userMessageChars,
                    responseChars,
                    systemPromptPreview,
                    userMessagePreview,
                    responsePreview
            );
        }
    }

    private static int lengthOf(String text) {
        return text == null ? 0 : text.length();
    }

    private static String preview(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String normalized = text.replaceAll("\\s+", " ").trim();
        if (normalized.length() <= PREVIEW_LIMIT) {
            return normalized;
        }
        return normalized.substring(0, PREVIEW_LIMIT) + "...[truncated]";
    }
}
