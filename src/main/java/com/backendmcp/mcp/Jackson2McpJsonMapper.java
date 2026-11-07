package com.backendmcp.mcp;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.TypeRef;

import java.io.IOException;
import java.lang.reflect.Type;

public class Jackson2McpJsonMapper implements McpJsonMapper {

    private final ObjectMapper objectMapper;

    public Jackson2McpJsonMapper() {
        this.objectMapper = new ObjectMapper();
    }

    public Jackson2McpJsonMapper(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public <T> T readValue(String content, Class<T> valueType) throws IOException {
        return objectMapper.readValue(content, valueType);
    }

    @Override
    public <T> T readValue(byte[] content, Class<T> valueType) throws IOException {
        return objectMapper.readValue(content, valueType);
    }

    @Override
    public <T> T readValue(String content, TypeRef<T> valueType) throws IOException {
        return objectMapper.readValue(content, objectMapper.getTypeFactory().constructType(valueType.getType()));
    }

    @Override
    public <T> T readValue(byte[] content, TypeRef<T> valueType) throws IOException {
        return objectMapper.readValue(content, objectMapper.getTypeFactory().constructType(valueType.getType()));
    }

    @Override
    public <T> T convertValue(Object fromValue, Class<T> toValueType) {
        return objectMapper.convertValue(fromValue, toValueType);
    }

    @Override
    public <T> T convertValue(Object fromValue, TypeRef<T> toValueType) {
        return objectMapper.convertValue(fromValue, objectMapper.getTypeFactory().constructType(toValueType.getType()));
    }

    @Override
    public String writeValueAsString(Object value) throws IOException {
        return objectMapper.writeValueAsString(value);
    }

    @Override
    public byte[] writeValueAsBytes(Object value) throws IOException {
        return objectMapper.writeValueAsBytes(value);
    }
}