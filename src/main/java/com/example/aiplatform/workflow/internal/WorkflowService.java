package com.example.aiplatform.workflow.internal;

import com.alibaba.cloud.ai.graph.GraphRepresentation;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.example.aiplatform.shared.exception.ApiException;
import com.example.aiplatform.workflow.internal.definition.WorkflowDefinition;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class WorkflowService {

    private final WorkflowRepository workflowRepository;
    private final WorkflowGraphBuilder graphBuilder;

    public WorkflowService(WorkflowRepository workflowRepository,
                           WorkflowGraphBuilder graphBuilder) {
        this.workflowRepository = workflowRepository;
        this.graphBuilder = graphBuilder;
    }

    public List<Workflow> listWorkflows(UUID tenantId) {
        return workflowRepository.findAllByTenantId(tenantId);
    }

    public Workflow getWorkflow(UUID id, UUID tenantId) {
        return workflowRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> ApiException.notFound("Workflow not found: " + id));
    }

    @Transactional
    public Workflow createWorkflow(UUID tenantId, String name, String description,
                                   WorkflowDefinition definition) {
        var workflow = new Workflow(tenantId, name, description, definition);
        return workflowRepository.save(workflow);
    }

    @Transactional
    public Workflow updateWorkflow(UUID id, UUID tenantId, String name, String description,
                                   WorkflowDefinition definition) {
        Workflow workflow = getWorkflow(id, tenantId);
        if (name != null) workflow.setName(name);
        if (description != null) workflow.setDescription(description);
        if (definition != null) workflow.setDefinition(definition);
        return workflowRepository.save(workflow);
    }

    @Transactional
    public void deleteWorkflow(UUID id, UUID tenantId) {
        Workflow workflow = getWorkflow(id, tenantId);
        workflowRepository.delete(workflow);
    }

    /**
     * Генерирует Mermaid-диаграмму воркфлоу через {@code StateGraph.getGraph(MERMAID)}.
     *
     * @return содержимое диаграммы в формате Mermaid DSL
     */
    public String getMermaidDiagram(UUID id, UUID tenantId) {
        Workflow workflow = getWorkflow(id, tenantId);
        try {
            StateGraph stateGraph = graphBuilder.buildStateGraph(workflow.getDefinition(), tenantId);
            return stateGraph.getGraph(GraphRepresentation.Type.MERMAID).content();
        } catch (Exception e) {
            throw ApiException.badRequest("Cannot generate diagram: " + e.getMessage());
        }
    }
}
