package com.nxin.framework.service.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PgVectorClient {

    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ObjectMapper objectMapper;

    public void rebuildClient() {
    }

    public void upsert(String collection,
                       List<String> ids,
                       List<List<Float>> embeddings,
                       List<String> documents,
                       List<Map<String, Object>> metadatas) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        for (int i = 0; i < ids.size(); i++) {
            String embeddingStr = vectorToPgString(embeddings.get(i));
            String metadataJson = toJsonString(metadatas.get(i));
            jdbcTemplate.update("""
                    INSERT INTO metadata_vector (id, collection, embedding, document, metadata)
                    VALUES (?, ?, ?::vector, ?, ?::jsonb)
                    ON CONFLICT (collection, id) DO UPDATE SET
                        embedding = EXCLUDED.embedding,
                        document = EXCLUDED.document,
                        metadata = EXCLUDED.metadata,
                        modify_time = CURRENT_TIMESTAMP
                    """,
                    ids.get(i),
                    collection,
                    embeddingStr,
                    documents.get(i),
                    metadataJson);
        }
    }

    public List<SearchResult> query(String collection,
                                    List<Float> queryEmbedding,
                                    Map<String, Object> where,
                                    int topK) {
        StringBuilder sql = new StringBuilder("""
                SELECT id, document, metadata, embedding <=> ?::vector AS distance
                FROM metadata_vector
                WHERE collection = ?
                """);
        List<Object> params = new ArrayList<>();
        params.add(vectorToPgString(queryEmbedding));
        params.add(collection);

        if (where != null && !where.isEmpty()) {
            String whereClause = buildWhereClause(where, params);
            if (!whereClause.isEmpty()) {
                sql.append(" AND ").append(whereClause);
            }
        }

        sql.append(" ORDER BY embedding <=> ?::vector LIMIT ?");
        params.add(vectorToPgString(queryEmbedding));
        params.add(topK);

        return jdbcTemplate.query(sql.toString(), (rs, rowNum) -> {
            Map<String, Object> metadata = parseJsonMetadata(rs.getString("metadata"));
            Double distance = rs.getDouble("distance");
            return new SearchResult(
                    rs.getString("id"),
                    rs.getString("document"),
                    metadata,
                    distance);
        }, params.toArray());
    }

    public void deleteByIds(String collection, List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        String placeholders = String.join(",", ids.stream().map(id -> "?").toList());
        List<Object> params = new ArrayList<>();
        params.add(collection);
        params.addAll(ids);
        jdbcTemplate.update(
                "DELETE FROM metadata_vector WHERE collection = ? AND id IN (" + placeholders + ")",
                params.toArray());
    }

    @SuppressWarnings("unchecked")
    private String buildWhereClause(Map<String, Object> where, List<Object> params) {
        List<String> conditions = new ArrayList<>();
        for (Map.Entry<String, Object> entry : where.entrySet()) {
            if ("$and".equals(entry.getKey()) && entry.getValue() instanceof List<?> list) {
                List<String> subConditions = new ArrayList<>();
                for (Object item : list) {
                    if (item instanceof Map<?, ?> map) {
                        String sub = buildWhereClause(toObjectMap(map), params);
                        if (!sub.isEmpty()) {
                            subConditions.add("(" + sub + ")");
                        }
                    }
                }
                if (!subConditions.isEmpty()) {
                    conditions.add("(" + String.join(" AND ", subConditions) + ")");
                }
            } else if (entry.getValue() instanceof Map<?, ?> opMap) {
                Object eqValue = opMap.get("$eq");
                if (eqValue != null) {
                    conditions.add("(metadata ->> '" + entry.getKey() + "') = ?");
                    params.add(String.valueOf(eqValue));
                    continue;
                }
                Object neValue = opMap.get("$ne");
                if (neValue != null) {
                    conditions.add("(metadata ->> '" + entry.getKey() + "') <> ?");
                    params.add(String.valueOf(neValue));
                }
            } else {
                conditions.add("(metadata ->> '" + entry.getKey() + "') = ?");
                params.add(String.valueOf(entry.getValue()));
            }
        }
        return String.join(" AND ", conditions);
    }

    private Map<String, Object> toObjectMap(Map<?, ?> map) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            result.put(String.valueOf(entry.getKey()), entry.getValue());
        }
        return result;
    }

    private String vectorToPgString(List<Float> vector) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < vector.size(); i++) {
            if (i > 0) {
                sb.append(",");
            }
            sb.append(vector.get(i));
        }
        sb.append("]");
        return sb.toString();
    }

    private String toJsonString(Map<String, Object> map) {
        try {
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return "{}";
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseJsonMetadata(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (Exception e) {
            return Map.of();
        }
    }

    public record SearchResult(String id, String document, Map<String, Object> metadata, Double distance) {
    }
}
