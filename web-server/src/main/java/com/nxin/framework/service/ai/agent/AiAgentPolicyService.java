package com.nxin.framework.service.ai.agent;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AiAgentPolicyService {
    public AiAgentPolicy policyFor(AiAgentRequest request) {
        AiAgentScenario scenario = request == null ? null : request.scenario();
        if (scenario == AiAgentScenario.NODE_FORM_CONFIG) {
            return new AiAgentPolicy(
                    "NODE_FORM_CONFIG",
                    List.of("schema.describe_form", "pdi.render_intent", "form.suggest_patch", "metadata.list_tables", "metadata.find_table", "metadata.list_fields", "metadata.describe_field", "sql.generate_sql"),
                    4,
                    4,
                    2000
            );
        }
        if (scenario == AiAgentScenario.GLOBAL_FLOW) {
            return new AiAgentPolicy(
                    "GLOBAL_FLOW",
                    List.of("flow.create_draft", "flow.apply_canvas", "flow.patch_canvas", "flow.fix_errors", "schema.describe_form"),
                    4,
                    4,
                    3000
            );
        }
        return new AiAgentPolicy("UNKNOWN", List.of(), 0, 0, 0);
    }
}
