package com.nxin.framework.controller.ai;

import com.nxin.framework.dto.ai.BusinessModelDtos;
import com.nxin.framework.service.ai.AssociationDiscoveryService;
import com.nxin.framework.service.ai.BusinessModelService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/ai/business-model")
public class BusinessModelController {
    @Autowired
    private BusinessModelService businessModelService;
    @Autowired
    private AssociationDiscoveryService associationDiscoveryService;

    @GetMapping("/synonyms")
    public ResponseEntity<?> listSynonyms(@RequestParam Long datasourceId,
                                          @RequestParam(required = false) String tableName) {
        return ResponseEntity.ok(businessModelService.listSynonyms(datasourceId, tableName));
    }

    @PostMapping("/synonyms")
    public ResponseEntity<?> createSynonym(@Valid @RequestBody BusinessModelDtos.SynonymSaveRequest request) {
        return ResponseEntity.ok(businessModelService.createSynonym(request));
    }

    @PutMapping("/synonyms/{id}")
    public ResponseEntity<?> updateSynonym(@PathVariable Long id,
                                           @Valid @RequestBody BusinessModelDtos.SynonymSaveRequest request) {
        return ResponseEntity.ok(businessModelService.updateSynonym(id, request));
    }

    @DeleteMapping("/synonyms/{id}")
    public ResponseEntity<?> deleteSynonym(@PathVariable Long id) {
        businessModelService.deleteSynonym(id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/enum-mappings")
    public ResponseEntity<?> listEnumMappings(@RequestParam Long datasourceId,
                                              @RequestParam(required = false) String tableName) {
        return ResponseEntity.ok(businessModelService.listEnumMappings(datasourceId, tableName));
    }

    @PostMapping("/enum-mappings")
    public ResponseEntity<?> createEnumMapping(@Valid @RequestBody BusinessModelDtos.EnumMappingSaveRequest request) {
        return ResponseEntity.ok(businessModelService.createEnumMapping(request));
    }

    @PutMapping("/enum-mappings/{id}")
    public ResponseEntity<?> updateEnumMapping(@PathVariable Long id,
                                               @Valid @RequestBody BusinessModelDtos.EnumMappingSaveRequest request) {
        return ResponseEntity.ok(businessModelService.updateEnumMapping(id, request));
    }

    @DeleteMapping("/enum-mappings/{id}")
    public ResponseEntity<?> deleteEnumMapping(@PathVariable Long id) {
        businessModelService.deleteEnumMapping(id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/associations")
    public ResponseEntity<?> listAssociations(@RequestParam Long datasourceId,
                                              @RequestParam(required = false) String tableName) {
        return ResponseEntity.ok(businessModelService.listAssociations(datasourceId, tableName));
    }

    @PostMapping("/associations")
    public ResponseEntity<?> createAssociation(@Valid @RequestBody BusinessModelDtos.AssociationSaveRequest request) {
        return ResponseEntity.ok(businessModelService.createAssociation(request));
    }

    @PutMapping("/associations/{id}")
    public ResponseEntity<?> updateAssociation(@PathVariable Long id,
                                               @Valid @RequestBody BusinessModelDtos.AssociationSaveRequest request) {
        return ResponseEntity.ok(businessModelService.updateAssociation(id, request));
    }

    @DeleteMapping("/associations/{id}")
    public ResponseEntity<?> deleteAssociation(@PathVariable Long id) {
        businessModelService.deleteAssociation(id);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/associations/discover")
    public ResponseEntity<?> discoverAssociations(@RequestParam Long datasourceId) {
        return ResponseEntity.ok(associationDiscoveryService.discover(datasourceId));
    }
}
