package com.example.aiplatform.tools.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface AgentToolRepository extends JpaRepository<AgentTool, AgentToolId> {

    @Query("SELECT at FROM AgentTool at JOIN FETCH at.tool WHERE at.id.agentId = :agentId")
    List<AgentTool> findByAgentId(UUID agentId);

    boolean existsById(AgentToolId id);

    void deleteById(AgentToolId id);
}
