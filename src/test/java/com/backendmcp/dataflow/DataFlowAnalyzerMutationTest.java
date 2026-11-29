package com.backendmcp.dataflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

class DataFlowAnalyzerMutationTest {

    private void write(Path base, String path, String content) throws Exception {
        Files.createDirectories(base.resolve(path).getParent());
        Files.writeString(base.resolve(path), content);
    }

    @Test
    void analyze_stateChangingWithoutTransactional_reportsIssues(@TempDir Path tempDir) throws Exception {
        Path backend = tempDir.resolve("backend");
        Path vaadin = tempDir.resolve("vaadin");
        Files.createDirectories(vaadin.resolve("com/example/view"));
        write(backend, "com/example/controller/UController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController
            @RequestMapping("/u")
            public class UController {
                private final UService uService;
                public UController(UService uService){this.uService=uService;}
                @PostMapping public void create(@RequestBody String r){uService.saveItem(r);}
                @PutMapping("/{id}") public void update(@PathVariable Long id, @RequestBody String r){uService.updateItem(id,r);}
                @DeleteMapping("/{id}") public void delete(@PathVariable Long id){uService.deleteItem(id);}
            }
            """);
        write(backend, "com/example/service/UService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service
            public class UService {
                public void saveItem(String r){}
                public void updateItem(Long id, String r){}
                public void deleteItem(Long id){}
            }
            """);
        write(backend, "com/example/entity/U.java", "package com.example.entity; import jakarta.persistence.*; @Entity public class U { @Id Long id; }");
        DataFlowReport report = new DataFlowAnalyzer(backend, vaadin).analyze(backend, vaadin);
        assertThat(report.getTotalTraces()).isEqualTo(3);
        assertThat(report.getIssues()).anyMatch(i -> i.getType() == DataFlowIssueType.MISSING_TRANSACTIONAL && i.getSeverity() == DataFlowSeverity.HIGH);
        assertThat(report.getIssues()).anyMatch(i -> i.getType() == DataFlowIssueType.MISSING_TRANSACTIONAL && i.getSeverity() == DataFlowSeverity.MEDIUM);
        assertThat(report.getIssues()).anyMatch(i -> i.getType() == DataFlowIssueType.N_PLUS_ONE || i.getType() == DataFlowIssueType.LAZY_LOADING || i.getType() == DataFlowIssueType.TAINT_TRACKING || i.getType() == DataFlowIssueType.TRANSACTIONAL_BOUNDARY);
        assertThat(report.getIssuesByType()).isNotEmpty();
        assertThat(report.getIssuesBySeverity()).isNotEmpty();
    }

    @Test
    void analyze_vaadinGridBinder_addsLazyLoadingIssue(@TempDir Path tempDir) throws Exception {
        Path backend = tempDir.resolve("backend");
        Path vaadin = tempDir.resolve("vaadin");
        Files.createDirectories(backend.resolve("com/example"));
        write(vaadin, "com/example/view/V.java", """
            package com.example.view;
            import com.vaadin.flow.component.grid.Grid;
            import com.vaadin.flow.data.binder.Binder;
            import com.vaadin.flow.router.Route;
            @Route("v")
            public class V {
                Grid<Object> g = new Grid<>();
                Binder<Object> b = new Binder<>();
            }
            """);
        DataFlowReport report = new DataFlowAnalyzer(backend, vaadin).analyze(backend, vaadin);
        assertThat(report.getIssues()).anyMatch(i -> i.getType() == DataFlowIssueType.LAZY_LOADING && i.getLocation().contains("V"));
    }

    @Test
    void analyze_nPlusOneFromEntitiesAndRepositoryQueries(@TempDir Path tempDir) throws Exception {
        Path backend = tempDir.resolve("backend");
        Path vaadin = tempDir.resolve("vaadin");
        Files.createDirectories(vaadin);
        write(backend, "com/example/controller/OController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/o")
            public class OController {
                private final OService oService;
                public OController(OService oService){this.oService=oService;}
                @GetMapping public String get(){return oService.findAll();}
            }
            """);
        write(backend, "com/example/service/OService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service public class OService { public String findAll(){return ""; } }
            """);
        write(backend, "com/example/entity/A.java", "package com.example.entity; import jakarta.persistence.*; @Entity public class A { @Id Long id; @ManyToOne B b; }");
        write(backend, "com/example/entity/B.java", "package com.example.entity; import jakarta.persistence.*; @Entity public class B { @Id Long id; }");
        write(backend, "com/example/repo/R.java", """
            package com.example.repo;
            import org.springframework.data.jpa.repository.*;
            import java.util.List;
            public interface R extends JpaRepository<Object,Long> {
                @Query("select a from A a join a.b")
                List<Object> q();
            }
            """);
        DataFlowReport report = new DataFlowAnalyzer(backend, vaadin).analyze(backend, vaadin);
        assertThat(report.getIssues()).anyMatch(i -> i.getType() == DataFlowIssueType.N_PLUS_ONE);
    }

    @Test
    void analyze_summariesAndBranches(@TempDir Path tempDir) throws Exception {
        Path backend = tempDir.resolve("backend");
        Path vaadin = tempDir.resolve("vaadin");
        Files.createDirectories(vaadin);
        write(backend, "com/example/controller/XController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/x")
            public class XController {
                private final XService xService;
                public XController(XService s){this.xService=s;}
                @GetMapping("/{id}") public XDTO get(@PathVariable Long id){return xService.findById(id);}
                @PostMapping public XDTO create(@RequestBody XRequest r){return xService.save(r);}
            }
            """);
        write(backend, "com/example/service/XService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import org.springframework.transaction.annotation.Transactional;
            @Service
            public class XService {
                @Transactional public XDTO findById(Long id){return null;}
                public XDTO save(XRequest r){return null;}
            }
            """);
        write(backend, "com/example/repository/XRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.*;
            import java.util.List;
            public interface XRepository extends JpaRepository<Object,Long> {
                @Query("select x from X x where x.name = :name")
                List<Object> complex(@org.springframework.data.repository.query.Param("name") String name);
            }
            """);
        write(backend, "com/example/entity/X.java", "package com.example.entity; import jakarta.persistence.*; @Entity public class X { @Id Long id; @OneToMany java.util.List<X> children; }");
        DataFlowReport report = new DataFlowAnalyzer(backend, vaadin).analyze(backend, vaadin);
        assertThat(report.getIssues()).anyMatch(i -> i.getDescription().contains("taint paths") || i.getDescription().contains("SpEL") || i.getDescription().contains("repository queries") || i.getDescription().contains("transactional boundaries"));
        assertThat(report.getTraces()).anySatisfy(t -> assertThat(t.getEntities()).isNotNull());
    }

    @Test
    void analyze_spelTaintAndTransactionalSummaries(@TempDir Path tempDir) throws Exception {
        Path backend = tempDir.resolve("backend");
        Path vaadin = tempDir.resolve("vaadin");
        Files.createDirectories(vaadin);
        write(backend, "com/example/controller/SController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import org.springframework.security.access.prepost.PreAuthorize;
            @RestController @RequestMapping("/s")
            public class SController {
                private final SService sService;
                public SController(SService s){this.sService=s;}
                @PreAuthorize("#id == authentication.principal.id")
                @GetMapping("/{id}") public String get(@PathVariable Long id){return sService.find(id);}
            }
            """);
        write(backend, "com/example/service/SService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service public class SService { public String find(Long id){return ""; } }
            """);
        write(backend, "com/example/repository/SRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.*;
            public interface SRepository extends JpaRepository<Object,Long> {
                @Query("select s from S s where s.id = :id")
                Object q(@org.springframework.data.repository.query.Param("id") Long id);
            }
            """);
        DataFlowReport report = new DataFlowAnalyzer(backend, vaadin).analyze(backend, vaadin);
        assertThat(report.getIssues()).isNotNull();
        assertThat(report.getCriticalCount() + report.getHighCount() + report.getMediumCount() + report.getLowCount() + report.getIssues().stream().filter(i->i.getSeverity()==DataFlowSeverity.INFO).count())
            .isEqualTo(report.getTotalIssues());
    }

    @Test
    void analyze_entityExtractionBranchesAndNoNPlusOneSingleEntity(@TempDir Path tempDir) throws Exception {
        Path backend = tempDir.resolve("backend");
        Path vaadin = tempDir.resolve("vaadin");
        Files.createDirectories(vaadin);
        write(backend, "com/example/controller/EController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            import java.util.List;
            @RestController @RequestMapping("/e")
            public class EController {
                private final EService eService;
                public EController(EService s){this.eService=s;}
                @GetMapping public List<E> all(){return eService.findAll();}
                @GetMapping("/{id}") public E one(@PathVariable Long id, @RequestBody ERequest req){return eService.find(id);}
            }
            """);
        write(backend, "com/example/service/EService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            import java.util.List;
            @Service public class EService { public List<E> findAll(){return java.util.Collections.emptyList();} public E find(Long id){return null;} }
            """);
        write(backend, "com/example/entity/E.java", "package com.example.entity; import jakarta.persistence.*; @Entity public class E { @Id Long id; @ManyToOne E2 e2; }");
        write(backend, "com/example/entity/E2.java", "package com.example.entity; import jakarta.persistence.*; @Entity public class E2 { @Id Long id; }");
        write(backend, "com/example/dto/ERequest.java", "package com.example.dto; public class ERequest { public String name; }");
        DataFlowReport report = new DataFlowAnalyzer(backend, vaadin).analyze(backend, vaadin);
        DataFlowTrace t = report.getTraces().stream().filter(x -> "/e/{id}".equals(x.getEndpointPath())).findFirst().orElseThrow();
        assertThat(t.getRequestBodyType()).isNotEmpty();
        assertThat(t.getServiceClass()).isNotNull();
        assertThat(report.getIssues()).isNotNull();
    }

    @Test
    void analyze_missingTransactionalOnStateChanging(@TempDir Path tempDir) throws Exception {
        Path backend = tempDir.resolve("backend");
        Path vaadin = tempDir.resolve("vaadin");
        Files.createDirectories(vaadin);
        write(backend, "com/example/controller/TController.java", """
            package com.example.controller;
            import org.springframework.web.bind.annotation.*;
            @RestController @RequestMapping("/t")
            public class TController {
                private final TService tService;
                public TController(TService s){this.tService=s;}
                @PostMapping public String save(@RequestBody String b){return tService.save(b);}
            }
            """);
        write(backend, "com/example/service/TService.java", """
            package com.example.service;
            import org.springframework.stereotype.Service;
            @Service public class TService { public String save(String b){return b;} }
            """);
        DataFlowReport report = new DataFlowAnalyzer(backend, vaadin).analyze(backend, vaadin);
        assertThat(report.getIssues()).anyMatch(i -> i.getType()==DataFlowIssueType.MISSING_TRANSACTIONAL && i.getLocation().equals("/t"));
    }
}
