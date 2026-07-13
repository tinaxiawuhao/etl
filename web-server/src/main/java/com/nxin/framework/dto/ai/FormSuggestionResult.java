package com.nxin.framework.dto.ai;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class FormSuggestionResult {
    private List<Item> suggestions;
    private String explanation;
    private double confidence;
    private boolean hasMetadata;

    public static FormSuggestionResult empty(String explanation) {
        return new FormSuggestionResult(List.of(), explanation, 0.0, false);
    }

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Item {
        private String title;
        private String targetPath;
        private Object value;
        private String explanation;
        private Double confidence;
    }
}
