package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SpelResolverImplTest {

    @Test
    void testResolveSpELInRepositoryQuery(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        Files.writeString(backendDir.resolve("com/example/repository/SecureRepository.java"), """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import com.example.entity.Document;
            public interface SecureRepository extends JpaRepository<Document, Long> {
                @Query("SELECT d FROM Document d WHERE d.owner = :#{principal.username}")
                Document findByOwner();
                
                @Query("SELECT d FROM Document d WHERE d.tenant = :#{@tenantService.getCurrentTenantId()}")
                List<Document> findByTenant();
                
                @Query("SELECT d FROM Document d WHERE d.type = :#{T(com.example.entity.DocumentType).PUBLIC}")
                List<Document> findPublicDocuments();
            }
            """);

        Files.writeString(backendDir.resolve("com/example/entity/Document.java"), """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class Document {
                @Id @GeneratedValue private Long id;
                private String owner;
                private String tenant;
                private String type;
            }
            """);

        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendDir);
        BackendModel model = backendAnalyzer.analyze(backendDir);
        SpelResolverImpl resolver = new SpelResolverImpl();
        List<SpelExpression> expressions = resolver.resolve(model);

        assertEquals(3, expressions.size());
        
        // Check principal.username
        var expr1 = expressions.stream().filter(e -> e.rawExpression().contains("principal.username")).findFirst().orElseThrow();
        assertEquals(SpelExpression.SpelType.QUERY_PARAMETER, expr1.type());
        assertTrue(expr1.isResolvable());
        
        // Check bean reference
        var expr2 = expressions.stream().filter(e -> e.rawExpression().contains("@tenantService")).findFirst().orElseThrow();
        assertEquals(SpelExpression.SpelType.QUERY_PARAMETER, expr2.type());
        assertTrue(expr2.references().stream().anyMatch(r -> r.kind() == SpelExpression.SpelReference.ReferenceKind.BEAN_REFERENCE));
        
        // Check type reference
        var expr3 = expressions.stream().filter(e -> e.rawExpression().contains("T(")).findFirst().orElseThrow();
        assertEquals(SpelExpression.SpelType.QUERY_PARAMETER, expr3.type());
        assertTrue(expr3.references().stream().anyMatch(r -> r.kind() == SpelExpression.SpelReference.ReferenceKind.TYPE_REFERENCE));
    }

    @Test
    void testResolveSpELWithRootAndThis(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        // Separate queries for each SpEL type to avoid confusion in filtering
        Files.writeString(backendDir.resolve("com/example/repository/RootRepository.java"), """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import com.example.entity.Item;
            import java.util.List;
            public interface RootRepository extends JpaRepository<Item, Long> {
                @Query("SELECT i FROM Item i WHERE i.owner = :#{#root.owner}")
                List<Item> findByRoot();
            }
            """);

        Files.writeString(backendDir.resolve("com/example/repository/ThisRepository.java"), """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import com.example.entity.Item;
            import java.util.List;
            public interface ThisRepository extends JpaRepository<Item, Long> {
                @Query("SELECT i FROM Item i WHERE i.shared = :#{#this.shared}")
                List<Item> findByThis();
            }
            """);

        Files.writeString(backendDir.resolve("com/example/repository/TargetRepository.java"), """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import com.example.entity.Item;
            import java.util.List;
            public interface TargetRepository extends JpaRepository<Item, Long> {
                @Query("SELECT i FROM Item i WHERE i.target = :#{#target.id}")
                List<Item> findByTarget();
            }
            """);

        Files.writeString(backendDir.resolve("com/example/entity/Item.java"), """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class Item {
                @Id @GeneratedValue private Long id;
                private String owner;
                private boolean shared;
                private String target;
            }
            """);

        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendDir);
        BackendModel model = backendAnalyzer.analyze(backendDir);
        SpelResolverImpl resolver = new SpelResolverImpl();
        List<SpelExpression> expressions = resolver.resolve(model);

        assertEquals(3, expressions.size());
        
        var expr1 = expressions.stream().filter(e -> e.rawExpression().contains("root.owner")).findFirst().orElseThrow();
        assertTrue(expr1.references().stream().anyMatch(r -> r.kind() == SpelExpression.SpelReference.ReferenceKind.ROOT_OBJECT));
        
        var expr2 = expressions.stream().filter(e -> e.rawExpression().contains("this.shared")).findFirst().orElseThrow();
        assertTrue(expr2.references().stream().anyMatch(r -> r.kind() == SpelExpression.SpelReference.ReferenceKind.THIS_REFERENCE));
        
        var expr3 = expressions.stream().filter(e -> e.rawExpression().contains("target.id")).findFirst().orElseThrow();
        assertTrue(expr3.references().stream().anyMatch(r -> r.kind() == SpelExpression.SpelReference.ReferenceKind.TARGET_REFERENCE));
    }

    @Test
    void testResolveReference() {
        SpelResolverImpl resolver = new SpelResolverImpl();
        var context = java.util.Map.of("param1", "String", "param2", "Integer");
        
        // Bean reference
        var ref1 = resolver.resolveReference("@myBean", context);
        assertEquals(SpelExpression.SpelReference.ReferenceKind.BEAN_REFERENCE, ref1.kind());
        assertTrue(ref1.isResolvable());
        
        // Type reference
        var ref2 = resolver.resolveReference("T(java.lang.String)", context);
        assertEquals(SpelExpression.SpelReference.ReferenceKind.TYPE_REFERENCE, ref2.kind());
        assertTrue(ref2.isResolvable());
        
        // Root reference
        var ref3 = resolver.resolveReference("#root.owner", context);
        assertEquals(SpelExpression.SpelReference.ReferenceKind.ROOT_OBJECT, ref3.kind());
        assertTrue(ref3.isResolvable());
        
        // Method parameter
        var ref4 = resolver.resolveReference("param1", context);
        assertEquals(SpelExpression.SpelReference.ReferenceKind.METHOD_PARAMETER, ref4.kind());
        assertTrue(ref4.isResolvable());
        assertEquals("String", ref4.resolvedType());
        
        // Unknown parameter
        var ref5 = resolver.resolveReference("unknown", context);
        assertEquals(SpelExpression.SpelReference.ReferenceKind.METHOD_PARAMETER, ref5.kind());
        assertFalse(ref5.isResolvable());
    }

    @Test
    void testIsResolvable() {
        SpelResolverImpl resolver = new SpelResolverImpl();
        
        var resolvable = new SpelExpression(
            "test", "Query", "TestRepo.method", 
            SpelExpression.SpelType.QUERY_PARAMETER,
            List.of(new SpelExpression.SpelReference("@bean", SpelExpression.SpelReference.ReferenceKind.BEAN_REFERENCE, "Object", true)),
            java.util.Map.of(), true, ""
        );
        assertTrue(resolver.isResolvable(resolvable));
        
        var unresolvable = new SpelExpression(
            "test", "Query", "TestRepo.method",
            SpelExpression.SpelType.QUERY_PARAMETER,
            List.of(new SpelExpression.SpelReference("@missing", SpelExpression.SpelReference.ReferenceKind.BEAN_REFERENCE, "Object", false)),
            java.util.Map.of(), false, "Bean not found"
        );
        assertFalse(resolver.isResolvable(unresolvable));
    }
}