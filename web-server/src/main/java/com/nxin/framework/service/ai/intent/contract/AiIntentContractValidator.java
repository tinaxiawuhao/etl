package com.nxin.framework.service.ai.intent.contract;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class AiIntentContractValidator {
    public AiIntentContractValidation validate(AiIntentContract contract) {
        if (contract == null) {
            return AiIntentContractValidation.invalid(List.of("intent contract 为空"));
        }
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        if ("unknown".equalsIgnoreCase(contract.domain())) {
            errors.add("intent contract 缺少 domain");
        }
        if ("unknown".equalsIgnoreCase(contract.operation())) {
            errors.add("intent contract 缺少 operation");
        }
        if (contract.nodeScoped()
                && contract.sqlDomain()
                && "node_form_suggestion".equalsIgnoreCase(contract.artifact())
                && !"sql".equalsIgnoreCase(String.valueOf(contract.outputTarget().get("resourceType")))) {
            warnings.add("节点 SQL 表单建议缺少 outputTarget.resourceType=sql");
        }
        return errors.isEmpty()
                ? AiIntentContractValidation.valid(warnings)
                : AiIntentContractValidation.invalid(errors);
    }
}
