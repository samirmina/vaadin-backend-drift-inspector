package com.backendmcp.dataflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DataFlowAnalyzerHardeningTest {

    @TempDir
    Path tempDir;

    private void write(Path root, String rel, String content) throws Exception {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content);
    }

    @Test
    void analyzePathVariantReturnsReportAndSummaries() throws Exception {
        Path backend = tempDir.resolve("b/com/e");
        Path vaadin = tempDir.resolve("v/com/e");
        Files.createDirectories(backend);
        Files.createDirectories(vaadin);
        Files.writeString(backend.resolve("C.java"), "package com.e; import org.springframework.web.bind.annotation.*; @RestController class C { @GetMapping(\"/x\") String x(){return \"\";} }");
        Files.writeString(backend.resolve("S.java"), "package com.e; @org.springframework.stereotype.Service class S { public void save(){}}");
        Files.writeString(backend.resolve("R.java"), "package com.e; interface R extends org.springframework.data.jpa.repository.JpaRepository<Object,Long>{}");
        DataFlowReport report = new DataFlowAnalyzer(tempDir.resolve("b"), tempDir.resolve("v")).analyze(tempDir.resolve("b"), tempDir.resolve("v"));
        assertNotNull(report);
        assertNotNull(report.getIssues());
        assertNotNull(report.getTraces());
    }

    @Test
    void missingTransactionalOnlyForMutatingWritesWithServiceAndNoBoundary() throws Exception {
        Path b = tempDir.resolve("b"); Path v = tempDir.resolve("v");
        Files.createDirectories(b); Files.createDirectories(v);
        write(b, "com/e/UserController.java", """
            package com.e;
            import org.springframework.web.bind.annotation.*;
            @RestController
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService){this.userService=userService;}
                @PostMapping("/api/users") public UserDTO create(@RequestBody CreateUserRequest req){ return userService.saveUser(req); }
                @GetMapping("/api/users") public java.util.List<UserDTO> list(){ return userService.findAll(); }
            }
            """);
        write(b, "com/e/UserService.java", """
            package com.e;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService {
                public UserDTO saveUser(CreateUserRequest req){ return null; }
                public java.util.List<UserDTO> findAll(){ return java.util.List.of(); }
            }
            """);
        write(b, "com/e/UserDTO.java", "package com.e; public class UserDTO {}");
        write(b, "com/e/CreateUserRequest.java", "package com.e; public class CreateUserRequest {}");
        DataFlowReport report = new DataFlowAnalyzer(b, v).analyze(b, v);
        long missing = report.getIssues().stream().filter(i -> i.getType() == DataFlowIssueType.MISSING_TRANSACTIONAL).count();
        assertTrue(missing >= 1, "issues=" + report.getIssues());
        assertTrue(report.getIssues().stream().anyMatch(i -> i.getType() == DataFlowIssueType.MISSING_TRANSACTIONAL && i.getLocation().contains("/api/users")));
        assertTrue(report.getIssues().stream().noneMatch(i -> i.getType() == DataFlowIssueType.MISSING_TRANSACTIONAL && "GET".equals(i.getMetadata().get("httpMethod")) && i.getLocation().contains("/api/users") && i.getLocation().contains("GET")), "issues=" + report.getIssues());
    }

    @Test
    void findRelatedEntitiesCoversReturnParamsAndServiceHeuristic() throws Exception {
        Path b = tempDir.resolve("b2"); Path v = tempDir.resolve("v2");
        Files.createDirectories(b); Files.createDirectories(v);
        write(b, "com/e/UserController.java", """
            package com.e;
            import org.springframework.web.bind.annotation.*;
            @RestController
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService){this.userService=userService;}
                @PostMapping("/api/users/{id}") public java.util.List<UserDTO> create(@RequestBody CreateUserRequest req, @PathVariable Long id){ return userService.findByUser(id); }
            }
            """);
        write(b, "com/e/UserService.java", """
            package com.e;
            import org.springframework.stereotype.Service;
            @Service
            public class UserService { public java.util.List<UserDTO> findByUser(Long id){ return java.util.List.of(); } }
            """);
        write(b, "com/e/UserDTO.java", "package com.e; public class UserDTO {}");
        write(b, "com/e/CreateUserRequest.java", "package com.e; public class CreateUserRequest {}");
        write(b, "com/e/Order.java", "package com.e; import jakarta.persistence.*; @Entity public class Order { @ManyToOne private User user; }");
        write(b, "com/e/User.java", "package com.e; import jakarta.persistence.*; @Entity public class User { @Id Long id; }");
        DataFlowReport report = new DataFlowAnalyzer(b, v).analyze(b, v);
        assertFalse(report.getTraces().isEmpty());
        List<String> entities = report.getTraces().get(0).getEntities();
        assertTrue(entities.stream().anyMatch(e -> e.contains("User")), "entities=" + entities);
    }

    @Test
    void summaryIssuesReflectBoundaryPresence() throws Exception {
        Path b = tempDir.resolve("b3"); Path v = tempDir.resolve("v3");
        Files.createDirectories(b); Files.createDirectories(v);
        write(b, "com/e/UserController.java", """
            package com.e;
            import org.springframework.web.bind.annotation.*;
            @RestController
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService){this.userService=userService;}
                @DeleteMapping("/api/users/{id}") public void delete(@PathVariable Long id){ userService.deleteUser(id); }
            }
            """);
        write(b, "com/e/UserService.java", """
            package com.e;
            import org.springframework.stereotype.Service;
            import org.springframework.transaction.annotation.Transactional;
            @Service
            public class UserService { @Transactional public void deleteUser(Long id){} }
            """);
        DataFlowReport report = new DataFlowAnalyzer(b, v).analyze(b, v);
        assertTrue(report.getIssues().stream().anyMatch(i -> i.getType() == DataFlowIssueType.TRANSACTIONAL_BOUNDARY && i.getSeverity() == DataFlowSeverity.INFO),
                "issues=" + report.getIssues());
    }

    @Test
    void entityExtractionNormalizesGenericsAndDtoSuffixes() throws Exception {
        Path b = tempDir.resolve("b4"); Path v = tempDir.resolve("v4");
        Files.createDirectories(b); Files.createDirectories(v);
        write(b, "com/e/UserController.java", """
            package com.e;
            import org.springframework.web.bind.annotation.*;
            import java.util.*;
            @RestController
            public class UserController {
                private final UserService userService;
                public UserController(UserService userService){this.userService=userService;}
                @PostMapping("/api/users") public java.util.List<UserResponseDTO> create(@RequestBody CreateUserRequest req){ return userService.save(req); }
            }
            """);
        write(b, "com/e/UserService.java", "package com.e; @org.springframework.stereotype.Service class UserService { public java.util.List<UserResponseDTO> save(CreateUserRequest req){ return java.util.List.of(); } }");
        write(b, "com/e/UserResponseDTO.java", "package com.e; public class UserResponseDTO {}");
        write(b, "com/e/CreateUserRequest.java", "package com.e; public class CreateUserRequest {}");
        DataFlowReport report = new DataFlowAnalyzer(b, v).analyze(b, v);
        List<String> entities = report.getTraces().isEmpty() ? List.of() : report.getTraces().get(0).getEntities();
        assertTrue(entities.stream().anyMatch(e -> e.equals("User") || e.equals("CreateUser")), "entities=" + entities);
        assertTrue(entities.stream().noneMatch(e -> e.contains("DTO") || e.contains("Request") || e.contains("Response")), "entities=" + entities);
    }
}
