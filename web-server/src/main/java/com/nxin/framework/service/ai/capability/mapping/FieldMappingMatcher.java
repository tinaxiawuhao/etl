package com.nxin.framework.service.ai.capability.mapping;

import com.nxin.framework.service.ai.lineage.SqlColumnSourceResolver.EnrichedField;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 字段映射匹配器：在源字段集合与目标字段集合之间建立对应关系。
 *
 * 多策略置信度评分（按优先级）：
 * 1. comment 精确相等（METADATA vs METADATA）→ 0.95
 * 2. comment 语义相似（METADATA vs METADATA）→ 0.85
 * 3. comment 语义相似（METADATA vs LLM_INFERRED）→ 0.65
 * 4. name 子串/同义词匹配 → 0.60
 * 5. type 兼容 → 0.30（兜底）
 *
 * 纯算法实现，不调用 LLM。
 */
@Component
public class FieldMappingMatcher {

    private static final double THRESHOLD = 0.30;

    /**
     * 执行匹配。
     *
     * @param sourceFields 源字段列表（A 节点富化后的字段）
     * @param targetFields 目标字段列表（B 表字段，含 comment）
     * @return 匹配结果列表
     */
    public List<FieldMatch> match(List<EnrichedField> sourceFields, List<TargetField> targetFields) {
        List<FieldMatch> result = new ArrayList<>();
        if (sourceFields == null || targetFields == null || sourceFields.isEmpty() || targetFields.isEmpty()) {
            return result;
        }
        // 标记已匹配的目标字段，避免多对一
        java.util.Set<String> matchedTargetNames = new java.util.HashSet<>();
        for (EnrichedField source : sourceFields) {
            FieldMatch best = findBestMatch(source, targetFields, matchedTargetNames);
            if (best != null) {
                matchedTargetNames.add(best.targetField());
                result.add(best);
            } else {
                result.add(FieldMatch.unmatched(source));
            }
        }
        return result;
    }

    private FieldMatch findBestMatch(EnrichedField source,
                                      List<TargetField> targetFields,
                                      java.util.Set<String> matchedTargetNames) {
        FieldMatch best = null;
        for (TargetField target : targetFields) {
            if (matchedTargetNames.contains(normalize(target.name()))) {
                continue;
            }
            double score = scoreMatch(source, target);
            if (score < THRESHOLD) {
                continue;
            }
            if (best == null || score > best.confidence()) {
                best = new FieldMatch(
                        source.name(),
                        target.name(),
                        score,
                        reasonFor(source, target, score)
                );
            }
        }
        return best;
    }

    private double scoreMatch(EnrichedField source, TargetField target) {
        double bestScore = 0.0;
        String sourceComment = blankToEmpty(source.comment());
        String targetComment = blankToEmpty(target.comment());
        String sourceName = normalize(source.name());
        String targetName = normalize(target.name());
        boolean sourceMetadata = "METADATA".equals(source.commentSource());
        boolean sourceInferred = "LLM_INFERRED".equals(source.commentSource());

        // 策略1: comment 精确相等（METADATA vs METADATA）
        if (!sourceComment.isEmpty() && !targetComment.isEmpty() && sourceMetadata) {
            if (sourceComment.equals(targetComment)) {
                bestScore = Math.max(bestScore, 0.95);
            }
        }
        // 策略2: comment 语义相似（METADATA vs METADATA）
        if (bestScore < 0.85 && !sourceComment.isEmpty() && !targetComment.isEmpty() && sourceMetadata) {
            if (commentSimilar(sourceComment, targetComment)) {
                bestScore = Math.max(bestScore, 0.85);
            }
        }
        // 策略3: comment 语义相似（METADATA vs LLM_INFERRED）
        if (bestScore < 0.65 && !sourceComment.isEmpty() && !targetComment.isEmpty() && sourceInferred) {
            if (commentSimilar(sourceComment, targetComment)) {
                bestScore = Math.max(bestScore, 0.65);
            }
        }
        // 策略4: name 子串/同义词匹配
        if (bestScore < 0.60) {
            double nameScore = nameMatchScore(sourceName, targetName);
            if (nameScore > 0) {
                bestScore = Math.max(bestScore, nameScore);
            }
        }
        // 策略5: type 兼容（兜底）
        if (bestScore < THRESHOLD) {
            double typeScore = typeMatchScore(source.type(), target.type());
            if (typeScore > 0) {
                bestScore = Math.max(bestScore, typeScore);
            }
        }
        return bestScore;
    }

    private boolean commentSimilar(String left, String right) {
        if (left.equals(right)) {
            return true;
        }
        // 包含关系与同义词集合匹配仅对含中文的注释生效。
        // 英文注释（常见为字段名本身，如 first_name/last_name）天然包含 name、date 等通用词根，
        // 走子串/同义词匹配会造成大量误匹配（如 first_name ≈ last_name、from_date ≈ birth_date）。
        // 英文注释的字段对应关系交由 nameMatchScore（策略4）处理。
        if (!hasChinese(left) && !hasChinese(right)) {
            return false;
        }
        // 包含关系
        if (left.contains(right) || right.contains(left)) {
            return true;
        }
        // 同义词集合匹配
        return synonymMatch(left, right);
    }

    private boolean hasChinese(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            if (Character.UnicodeScript.of(text.charAt(i)) == Character.UnicodeScript.HAN) {
                return true;
            }
        }
        return false;
    }

    private boolean synonymMatch(String left, String right) {
        String normalizedLeft = normalize(left);
        String normalizedRight = normalize(right);
        for (String[] group : SYNONYM_GROUPS) {
            boolean leftMatch = false;
            boolean rightMatch = false;
            for (String synonym : group) {
                if (normalizedLeft.contains(synonym)) {
                    leftMatch = true;
                }
                if (normalizedRight.contains(synonym)) {
                    rightMatch = true;
                }
            }
            if (leftMatch && rightMatch) {
                return true;
            }
        }
        return false;
    }

    private double nameMatchScore(String sourceName, String targetName) {
        if (sourceName.isEmpty() || targetName.isEmpty()) {
            return 0;
        }
        // normalize 已做 toSnakeCase 归一化，此处直接比较
        if (sourceName.equals(targetName)) {
            return 0.60;
        }
        // 子串匹配（name_bak 包含 name）
        if (targetName.contains(sourceName) || sourceName.contains(targetName)) {
            return 0.55;
        }
        // 去除常见后缀后匹配（_bak, _new, _old, _target, _src, _dst）
        String strippedSource = stripCommonSuffix(sourceName);
        String strippedTarget = stripCommonSuffix(targetName);
        if (!strippedSource.equals(sourceName) || !strippedTarget.equals(targetName)) {
            if (strippedSource.equals(strippedTarget)) {
                return 0.58;
            }
        }
        return 0;
    }

    /**
     * 将 camelCase / PascalCase 转为 snake_case，已是 snake_case 则原样返回。
     * 用于消除 dateKey ≈ date_key 这类命名风格差异。
     */
    private String toSnakeCase(String name) {
        if (name == null || name.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(name.length() + 4);
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isUpperCase(c)) {
                if (i > 0 && name.charAt(i - 1) != '_') {
                    sb.append('_');
                }
                sb.append(Character.toLowerCase(c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private double typeMatchScore(String sourceType, String targetType) {
        if (sourceType == null || targetType == null || sourceType.isBlank() || targetType.isBlank()) {
            return 0;
        }
        String source = sourceType.toUpperCase(Locale.ROOT);
        String target = targetType.toUpperCase(Locale.ROOT);
        if (source.equals(target)) {
            // 仅类型相同不足以建立字段对应关系（dept_no 与 gender 常同为 INT，
            // from_date 与 birth_date 常同为 DATE）。降分到 THRESHOLD 之下，
            // 作为元信息保留但不触发匹配。
            return 0.20;
        }
        // 字符串类型族兼容
        if (isStringType(source) && isStringType(target)) {
            return 0.15;
        }
        // 数值类型族兼容
        if (isNumericType(source) && isNumericType(target)) {
            return 0.15;
        }
        return 0;
    }

    private boolean isStringType(String type) {
        return type.contains("CHAR") || type.contains("TEXT") || type.contains("STRING") || type.contains("VARCHAR");
    }

    private boolean isNumericType(String type) {
        return type.contains("INT") || type.contains("DECIMAL") || type.contains("NUMERIC")
                || type.contains("FLOAT") || type.contains("DOUBLE") || type.contains("BIGINT");
    }

    private String stripCommonSuffix(String name) {
        String[] suffixes = {"_bak", "_new", "_old", "_target", "_src", "_dst", "_backup", "_tmp", "_temp"};
        for (String suffix : suffixes) {
            if (name.endsWith(suffix)) {
                return name.substring(0, name.length() - suffix.length());
            }
        }
        return name;
    }

    private String reasonFor(EnrichedField source, TargetField target, double score) {
        String sourceComment = blankToEmpty(source.comment());
        String targetComment = blankToEmpty(target.comment());
        if (score >= 0.95) {
            return "注释精确匹配：" + sourceComment;
        }
        if (score >= 0.85) {
            return "注释语义相似：" + sourceComment + " ≈ " + targetComment;
        }
        if (score >= 0.65) {
            return "注释推理匹配：" + sourceComment + " ≈ " + targetComment;
        }
        if (score >= 0.55) {
            return "名称包含关系：" + source.name() + " / " + target.name();
        }
        if (score >= 0.50) {
            return "名称去后缀匹配：" + source.name() + " / " + target.name();
        }
        if (score >= THRESHOLD) {
            return "类型兼容：" + source.type() + " / " + target.type();
        }
        return "低置信度匹配";
    }

    private String blankToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private String normalize(String value) {
        if (value == null) {
            return "";
        }
        return toSnakeCase(value.trim());
    }

    /**
     * 匹配结果记录。
     */
    public record FieldMatch(
            String sourceField,
            String targetField,
            double confidence,
            String reason
    ) {
        public static FieldMatch unmatched(EnrichedField source) {
            return new FieldMatch(source.name(), "", 0.0, "未找到匹配的目标字段");
        }

        public boolean matched() {
            return targetField != null && !targetField.isBlank();
        }

        public Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("source", sourceField);
            map.put("target", targetField);
            map.put("confidence", Math.round(confidence * 100) / 100.0);
            map.put("reason", reason);
            return map;
        }
    }

    /**
     * 目标字段（B 表字段）。
     */
    public record TargetField(String name, String comment, String type) {
        public static TargetField of(String name, String comment, String type) {
            return new TargetField(
                    name == null ? "" : name,
                    comment == null ? "" : comment,
                    type == null ? "" : type
            );
        }
    }

    /**
     * 常见同义词组（用于 comment 语义匹配）。
     */
    private static final String[][] SYNONYM_GROUPS = {
            {"姓名", "名称", "名字", "name", "fullname", "full_name"},
            {"年龄", "岁数", "age"},
            {"性别", "gender", "sex"},
            {"电话", "手机", "phone", "mobile", "telephone"},
            {"邮箱", "email", "mail"},
            {"地址", "address"},
            {"编号", "id", "code"},
            {"部门", "department", "dept"},
            {"职位", "position", "title", "job"},
            {"薪资", "工资", "salary", "wage"},
            {"入职", "入职日期", "hire_date", "hiredate", "join_date"},
            {"离职", "离职日期", "leave_date", "resign_date"},
            {"状态", "status", "state"},
            {"类型", "type", "category"},
            {"描述", "备注", "说明", "comment", "remark", "description"},
            {"创建", "create", "created"},
            {"更新", "修改", "update", "modified"},
            {"删除", "delete", "removed"},
            {"时间", "日期", "time", "date"},
            {"城市", "city"},
            {"省份", "省", "province"},
            {"国家", "country", "nation"}
    };
}
