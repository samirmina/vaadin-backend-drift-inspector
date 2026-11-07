package com.backendmcp.report;

import com.backendmcp.model.DriftReport;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.File;
import java.io.IOException;

public class JsonReportGenerator {

    private final ObjectMapper mapper;

    public JsonReportGenerator() {
        this.mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .enable(SerializationFeature.INDENT_OUTPUT)
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    }

    public void write(DriftReport report, File outputFile) throws IOException {
        mapper.writeValue(outputFile, report);
    }

    public String toJson(DriftReport report) throws IOException {
        return mapper.writeValueAsString(report);
    }
}
