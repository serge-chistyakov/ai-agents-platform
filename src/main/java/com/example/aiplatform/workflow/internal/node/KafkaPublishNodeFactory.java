package com.example.aiplatform.workflow.internal.node;

import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.example.aiplatform.workflow.internal.definition.NodeDefinition;
import com.example.aiplatform.workflow.internal.definition.NodeType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

/**
 * Публикует сообщение в Kafka-топик.
 * Конфигурация: topic, keyTemplate (${key} substitution), valueTemplate.
 */
@Component
class KafkaPublishNodeFactory implements WorkflowNodeFactory {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final ObjectMapper objectMapper;

    KafkaPublishNodeFactory(KafkaTemplate<String, Object> kafkaTemplate,
                            ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public NodeType supports() { return NodeType.KAFKA_PUBLISH; }

    @Override
    public NodeAction create(NodeDefinition def, UUID tenantId) {
        String topic = def.configString("topic");
        String keyTemplate = def.configString("keyTemplate");
        String valueTemplate = def.configString("valueTemplate");
        String valueKey = def.configString("valueKey");

        return state -> {
            Map<String, Object> data = state.data();
            String key = keyTemplate != null
                    ? interpolate(keyTemplate, data)
                    : UUID.randomUUID().toString();

            Object value;
            if (valueKey != null) {
                value = data.get(valueKey);
            } else if (valueTemplate != null) {
                value = interpolate(valueTemplate, data);
            } else {
                value = objectMapper.writeValueAsString(data);
            }

            kafkaTemplate.send(topic, key, value);
            return Map.of();
        };
    }

    private String interpolate(String template, Map<String, Object> state) {
        String result = template;
        for (Map.Entry<String, Object> entry : state.entrySet()) {
            result = result.replace("${" + entry.getKey() + "}",
                    entry.getValue() == null ? "" : entry.getValue().toString());
        }
        return result;
    }
}
