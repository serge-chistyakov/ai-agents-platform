package com.example.aiplatform.tools.internal;

public enum ToolType {
    /** Вызов внешнего REST API */
    HTTP_API,
    /** Инструмент через MCP (Model Context Protocol) */
    MCP,
    /** Java-функция (встроенная логика) */
    FUNCTION
}
