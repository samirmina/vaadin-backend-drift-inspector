package com.backendmcp.report;

import com.backendmcp.model.DriftReport;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class JsonReportGenerator {

    private final ObjectMapper mapper;

    public JsonReportGenerator() {
        this.mapper = new ObjectMapper();
        mapper.enable(SerializationFeature.INDENT_OUTPUT);
    }

    public void generate(DriftReport report, Path outputFile) throws IOException {
        String json = mapper.writeValueAsString(report);
        Files.writeString(outputFile, json);
    }
}