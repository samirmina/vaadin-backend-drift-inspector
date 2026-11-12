package com.backendmcp.tracing;

import java.time.Instant;

public class MethodStats {
    private final String className;
    private final String methodName;
    private long callCount = 0;
    private long totalDurationNanos = 0;
    private long minDurationNanos = Long.MAX_VALUE;
    private long maxDurationNanos = 0;
    private long exceptionCount = 0;
    private Instant firstCall;
    private Instant lastCall;

    public MethodStats(String className, String methodName) {
        this.className = className;
        this.methodName = methodName;
    }

    public synchronized void recordCall(long durationNanos, boolean exception) {
        callCount++;
        totalDurationNanos += durationNanos;
        minDurationNanos = Math.min(minDurationNanos, durationNanos);
        maxDurationNanos = Math.max(maxDurationNanos, durationNanos);
        if (exception) exceptionCount++;
        
        Instant now = Instant.now();
        if (firstCall == null) firstCall = now;
        lastCall = now;
    }

    public String getClassName() { return className; }
    public String getMethodName() { return methodName; }
    public long getCallCount() { return callCount; }
    public long getTotalDurationNanos() { return totalDurationNanos; }
    public long getMinDurationNanos() { return minDurationNanos == Long.MAX_VALUE ? 0 : minDurationNanos; }
    public long getMaxDurationNanos() { return maxDurationNanos; }
    public long getExceptionCount() { return exceptionCount; }
    public double getAvgDurationNanos() { return callCount > 0 ? (double) totalDurationNanos / callCount : 0; }
    public Instant getFirstCall() { return firstCall; }
    public Instant getLastCall() { return lastCall; }

    public String toJson() {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"class\":\"").append(escapeJson(className)).append("\",");
        sb.append("\"method\":\"").append(escapeJson(methodName)).append("\",");
        sb.append("\"callCount\":").append(callCount).append(",");
        sb.append("\"totalDurationNanos\":").append(totalDurationNanos).append(",");
        sb.append("\"minDurationNanos\":").append(getMinDurationNanos()).append(",");
        sb.append("\"maxDurationNanos\":").append(maxDurationNanos).append(",");
        sb.append("\"avgDurationNanos\":").append(String.format("%.2f", getAvgDurationNanos())).append(",");
        sb.append("\"exceptionCount\":").append(exceptionCount).append(",");
        sb.append("\"firstCall\":\"").append(firstCall != null ? firstCall.toString() : "").append("\",");
        sb.append("\"lastCall\":\"").append(lastCall != null ? lastCall.toString() : "").append("\"");
        sb.append("}");
        return sb.toString();
    }

    private String escapeJson(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r").replace("\t", "\\t");
    }
}