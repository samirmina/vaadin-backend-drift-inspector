package com.backendmcp.verification;

import com.backendmcp.config.ConfigLoader;
import com.backendmcp.config.DriftInspectorConfig;
import com.backendmcp.platform.BuildResult;
import com.backendmcp.platform.ProjectBuilder;
import com.backendmcp.platform.TargetProject;

import java.io.IOException;
import java.io.StringReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/**
 * Analyzes JaCoCo coverage data to detect dead/uncovered code in target projects.
 * Parses JaCoCo XML reports and identifies classes/methods/lines with zero coverage.
 * <p>
 * Enforces a hard 99.9% coverage gate: if any coverage metric falls below the
 * configured threshold (default 99.9%), analysis is blocked and an error is returned.
 */
public class DeadCodeDetector {

    private final TargetProject project;
    private final Path jacocoReportPath;
    private final DriftInspectorConfig config;

    public DeadCodeDetector(TargetProject project) {
        this.project = project;
        this.jacocoReportPath = project.root().resolve("target/site/jacoco/jacoco.xml");
        this.config = ConfigLoader.load(project.root().resolve("drift-inspector.yaml"));
    }

    public DeadCodeDetector(TargetProject project, Path jacocoReportPath) {
        this.project = project;
        this.jacocoReportPath = jacocoReportPath;
        this.config = ConfigLoader.load(project.root().resolve("drift-inspector.yaml"));
    }

    public DeadCodeReport analyze() {
        if (!Files.exists(jacocoReportPath)) {
            return new DeadCodeReport(List.of(), List.of(), List.of(), 0, 0, 0, 0, 0, 0, 0, 0, 0,
                "No JaCoCo report found at: " + jacocoReportPath);
        }

        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setValidating(false);
            factory.setNamespaceAware(false);
            factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
            factory.setFeature("http://xml.org/sax/features/validation", false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            builder.setEntityResolver((publicId, systemId) -> new InputSource(new StringReader("")));
            Document doc = builder.parse(jacocoReportPath.toFile());
            doc.getDocumentElement().normalize();

            Element root = doc.getDocumentElement();
            List<DeadClass> deadClasses = new ArrayList<>();
            List<DeadMethod> deadMethods = new ArrayList<>();
            List<DeadLine> deadLines = new ArrayList<>();

            int totalClasses = 0;
            int coveredClasses = 0;
            int totalMethods = 0;
            int coveredMethods = 0;
            int totalLines = 0;
            int coveredLines = 0;

            NodeList packages = root.getElementsByTagName("package");
            for (int i = 0; i < packages.getLength(); i++) {
                Element pkg = (Element) packages.item(i);
                String packageName = pkg.getAttribute("name").replace('/', '.');

                NodeList classes = pkg.getElementsByTagName("class");
                for (int j = 0; j < classes.getLength(); j++) {
                    Element clazz = (Element) classes.item(j);
                    String className = clazz.getAttribute("name");
                    String fullClassName = packageName + "." + className;

                    totalClasses++;

                    // Class coverage
                    Element classCounter = findCounter(clazz, "CLASS");
                    int classCovered = classCounter != null ? Integer.parseInt(classCounter.getAttribute("covered")) : 0;
                    int classMissed = classCounter != null ? Integer.parseInt(classCounter.getAttribute("missed")) : 0;

                    if (classCovered == 0) {
                        deadClasses.add(new DeadClass(fullClassName, packageName, className, classMissed, 0));
                    } else {
                        coveredClasses++;
                    }

                    // Method coverage
                    NodeList methods = clazz.getElementsByTagName("method");
                    for (int k = 0; k < methods.getLength(); k++) {
                        Element method = (Element) methods.item(k);
                        totalMethods++;

                        Element methodCounter = findCounter(method, "METHOD");
                        int methodCovered = methodCounter != null ? Integer.parseInt(methodCounter.getAttribute("covered")) : 0;
                        int methodMissed = methodCounter != null ? Integer.parseInt(methodCounter.getAttribute("missed")) : 0;

                        if (methodCovered == 0) {
                            String methodName = method.getAttribute("name");
                            String methodDesc = method.getAttribute("desc");
                            deadMethods.add(new DeadMethod(fullClassName, methodName, methodDesc, methodMissed));
                        } else {
                            coveredMethods++;
                        }
                    }

                    // Line coverage
                    NodeList lines = clazz.getElementsByTagName("line");
                    for (int k = 0; k < lines.getLength(); k++) {
                        Element line = (Element) lines.item(k);
                        totalLines++;

                        int lineNumber = Integer.parseInt(line.getAttribute("nr"));
                        int lineCovered = Integer.parseInt(line.getAttribute("ci"));

                        if (lineCovered == 0) {
                            deadLines.add(new DeadLine(fullClassName, lineNumber));
                        } else {
                            coveredLines++;
                        }
                    }
                }
            }

            double classCoverage = totalClasses > 0 ? (double) coveredClasses / totalClasses * 100 : 100;
            double methodCoverage = totalMethods > 0 ? (double) coveredMethods / totalMethods * 100 : 100;
            double lineCoverage = totalLines > 0 ? (double) coveredLines / totalLines * 100 : 100;

            // Enforce hard 99.9% coverage gate
            if (config.coverageThreshold.enforceCoverageGate) {
                String gateFailure = checkCoverageGate(classCoverage, methodCoverage, lineCoverage);
                if (gateFailure != null) {
                    return new DeadCodeReport(deadClasses, deadMethods, deadLines,
                        totalClasses, coveredClasses, totalMethods, coveredMethods, totalLines, coveredLines,
                        classCoverage, methodCoverage, lineCoverage, gateFailure);
                }
            }

            return new DeadCodeReport(deadClasses, deadMethods, deadLines,
                totalClasses, coveredClasses, totalMethods, coveredMethods, totalLines, coveredLines,
                classCoverage, methodCoverage, lineCoverage, null);

        } catch (Exception e) {
            return new DeadCodeReport(List.of(), List.of(), List.of(), 0, 0, 0, 0, 0, 0, 0, 0, 0,
                "Error parsing JaCoCo report: " + e.getMessage());
        }
    }

    private String checkCoverageGate(double classCoverage, double methodCoverage, double lineCoverage) {
        List<String> failures = new ArrayList<>();

        if (lineCoverage < config.coverageThreshold.minLineCoveragePercent) {
            failures.add("Line coverage " + String.format("%.1f%%", lineCoverage)
                + " is below required minimum of " + config.coverageThreshold.minLineCoveragePercent + "%");
        }

        if (branchCoverageApplicable() && methodCoverage < config.coverageThreshold.minMethodCoveragePercent) {
            failures.add("Method coverage " + String.format("%.1f%%", methodCoverage)
                + " is below required minimum of " + config.coverageThreshold.minMethodCoveragePercent + "%");
        }

        if (classCoverage < config.coverageThreshold.minClassCoveragePercent) {
            failures.add("Class coverage " + String.format("%.1f%%", classCoverage)
                + " is below required minimum of " + config.coverageThreshold.minClassCoveragePercent + "%");
        }

        if (!failures.isEmpty()) {
            StringBuilder sb = new StringBuilder("Coverage gate failed: project does not meet 99.9% minimum coverage requirement.\n");
            for (String f : failures) {
                sb.append("  - ").append(f).append("\n");
            }
            sb.append("Analysis blocked until coverage meets threshold.");
            return sb.toString();
        }

        return null;
    }

    private boolean branchCoverageApplicable() {
        return true;
    }

    private Element findCounter(Element parent, String type) {
        NodeList counters = parent.getElementsByTagName("counter");
        for (int i = 0; i < counters.getLength(); i++) {
            Element counter = (Element) counters.item(i);
            if (type.equals(counter.getAttribute("type"))) {
                return counter;
            }
        }
        return null;
    }

    public static class Builder {
        private TargetProject project;
        private Path jacocoReportPath;

        public Builder project(TargetProject project) {
            this.project = project;
            return this;
        }

        public Builder jacocoReportPath(Path path) {
            this.jacocoReportPath = path;
            return this;
        }

        public DeadCodeDetector build() {
            if (project == null) {
                throw new IllegalStateException("Project required");
            }
            if (jacocoReportPath != null) {
                return new DeadCodeDetector(project, jacocoReportPath);
            }
            return new DeadCodeDetector(project);
        }
    }
}