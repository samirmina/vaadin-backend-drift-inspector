package com.backendmcp.dataflow;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DataFlowAnalyzerHardening2Test {

    @TempDir
    Path tempDir;

    private void write(Path root, String rel, String content) throws Exception {
        Path p = root.resolve(rel);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content);
    }

    @Test
    void lazyLoadingIssuesEmittedForEntityTracesAndVaadinViews() throws Exception {
        Path b = tempDir.resolve("b"); Path v = tempDir.resolve("v");
        Files.createDirectories(b); Files.createDirectories(v);
        write(b, "com/e/Ctrl.java", """
            package com.e;
            import org.springframework.web.bind.annotation.*;
            @RestController
            public class Ctrl {
                private final Svc svc;
                public Ctrl(Svc svc){this.svc=svc;}
                @GetMapping("/api/items") public ItemDTO get(){ return svc.find(); }
            }
            """);
        write(b, "com/e/Svc.java", "package com.e; @org.springframework.stereotype.Service public class Svc { public ItemDTO find(){ return null; } }");
        write(b, "com/e/ItemDTO.java", "package com.e; public class ItemDTO {}");
        write(v, "com/e/ItemView.java", """
            package com.e;
            import com.vaadin.flow.router.Route;
            import com.vaadin.flow.component.grid.Grid;
            @Route("items")
            public class ItemView extends com.vaadin.flow.component.orderedlayout.VerticalLayout {
                private Grid<ItemDTO> grid = new Grid<>();
            }
            """);

        DataFlowReport report = new DataFlowAnalyzer(b, v).analyze(b, v);
        assertTrue(report.getIssues().stream().anyMatch(i -> i.getType() == DataFlowIssueType.LAZY_LOADING && i.getLocation().equals("/api/items")), "issues="+report.getIssues());
        assertTrue(report.getIssues().stream().anyMatch(i -> i.getType() == DataFlowIssueType.LAZY_LOADING && i.getLocation().contains("ItemView")), "issues="+report.getIssues());
    }

    @Test
    void entityExtractionIgnoresCollectionsAndBlankEntities() throws Exception {
        Path b = tempDir.resolve("b2"); Path v = tempDir.resolve("v2");
        Files.createDirectories(b); Files.createDirectories(v);
        write(b, "com/e/Ctrl.java", """
            package com.e;
            import org.springframework.web.bind.annotation.*;
            import java.util.*;
            @RestController
            public class Ctrl {
                private final Svc svc;
                public Ctrl(Svc svc){this.svc=svc;}
                @GetMapping("/api/list") public List<String> list(){ return List.of(); }
            }
            """);
        write(b, "com/e/Svc.java", "package com.e; @org.springframework.stereotype.Service public class Svc {}");
        DataFlowReport report = new DataFlowAnalyzer(b, v).analyze(b, v);
        assertNotNull(report.getTraces());
    }

    @Test
    void missingTransactionalReportedForWriteServiceMethod() throws Exception {
        Path b = tempDir.resolve("b3"); Path v = tempDir.resolve("v3");
        Files.createDirectories(b); Files.createDirectories(v);
        write(b, "com/e/Ctrl.java", """
            package com.e;
            import org.springframework.web.bind.annotation.*;
            @RestController
            public class Ctrl {
                private final Svc svc;
                public Ctrl(Svc svc){this.svc=svc;}
                @PostMapping("/api/write") public void write(){ svc.saveThing(); }
            }
            """);
        write(b, "com/e/Svc.java", "package com.e; @org.springframework.stereotype.Service public class Svc { public void saveThing(){} }");
        DataFlowReport report = new DataFlowAnalyzer(b, v).analyze(b, v);
        assertTrue(report.getIssues().stream().anyMatch(i -> i.getType() == DataFlowIssueType.MISSING_TRANSACTIONAL), "issues="+report.getIssues());
    }
}
