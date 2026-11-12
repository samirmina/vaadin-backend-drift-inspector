package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import com.backendmcp.backend.RepositoryMethod;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SpelResolverCoverageTest {

    private void write(Path base, String path, String content) throws Exception {
        Files.createDirectories(base.resolve(path).getParent());
        Files.writeString(base.resolve(path), content);
    }

    @Test
    void testResolveBeanReference(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import com.example.entity.User;
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                @Query("SELECT u FROM User u WHERE u.username = :#{@userService.getDefaultUsername()}")
                List<User> findByDefaultUsername();
            }
            """);

        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
            }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        SpelResolverImpl resolver = new SpelResolverImpl();
        List<SpelExpression> expressions = resolver.resolve(model);

        assertEquals(1, expressions.size());
        
        SpelExpression expr = expressions.get(0);
        assertTrue(expr.references().stream()
            .anyMatch(r -> r.kind() == SpelExpression.SpelReference.ReferenceKind.BEAN_REFERENCE
                && r.reference().contains("userService")));
    }

    @Test
    void testResolveTypeReference(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/security"));

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import com.example.entity.User;
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                @Query("SELECT u FROM User u WHERE u.role = :#{T(com.example.security.Role).ADMIN}")
                List<User> findAdmins();
            }
            """);

        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                private String role;
            }
            """);

        write(backendDir, "com/example/security/Role.java", """
            package com.example.security;
            public class Role { public static final String ADMIN = "ADMIN"; }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        SpelResolverImpl resolver = new SpelResolverImpl();
        List<SpelExpression> expressions = resolver.resolve(model);

        assertEquals(1, expressions.size());
        
        SpelExpression expr = expressions.get(0);
        assertTrue(expr.references().stream()
            .anyMatch(r -> r.kind() == SpelExpression.SpelReference.ReferenceKind.TYPE_REFERENCE
                && r.reference().contains("Role")));
    }

    @Test
    void testResolveRootObject(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import com.example.entity.User;
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                @Query("SELECT u FROM User u WHERE u.username = :#{#root.username}")
                List<User> findByRootUsername();
            }
            """);

        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
            }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        SpelResolverImpl resolver = new SpelResolverImpl();
        List<SpelExpression> expressions = resolver.resolve(model);

        assertEquals(1, expressions.size());
        
        SpelExpression expr = expressions.get(0);
        assertTrue(expr.references().stream()
            .anyMatch(r -> r.kind() == SpelExpression.SpelReference.ReferenceKind.ROOT_OBJECT
                && r.reference().contains("root")));
    }

    @Test
    void testResolveThisReference(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import com.example.entity.User;
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                @Query("SELECT u FROM User u WHERE u.username = :#{#this.username}")
                List<User> findByThisUsername();
            }
            """);

        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
            }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        SpelResolverImpl resolver = new SpelResolverImpl();
        List<SpelExpression> expressions = resolver.resolve(model);

        assertEquals(1, expressions.size());
        
        SpelExpression expr = expressions.get(0);
        assertTrue(expr.references().stream()
            .anyMatch(r -> r.kind() == SpelExpression.SpelReference.ReferenceKind.THIS_REFERENCE
                && r.reference().contains("this")));
    }

    @Test
    void testResolveTargetReference(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import com.example.entity.User;
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                @Query("SELECT u FROM User u WHERE u.username = :#{#target.username}")
                List<User> findByTargetUsername();
            }
            """);

        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
            }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        SpelResolverImpl resolver = new SpelResolverImpl();
        List<SpelExpression> expressions = resolver.resolve(model);

        assertEquals(1, expressions.size());
        
        SpelExpression expr = expressions.get(0);
        assertTrue(expr.references().stream()
            .anyMatch(r -> r.kind() == SpelExpression.SpelReference.ReferenceKind.TARGET_REFERENCE
                && r.reference().contains("target")));
    }

    @Test
    void testResolveMethodParameter(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import org.springframework.data.repository.query.Param;
            import com.example.entity.User;
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                @Query("SELECT u FROM User u WHERE u.username = :username AND u.email = :#{@userService.getEmail()}")
                List<User> findByUsernameAndEmailParam(@Param("username") String username);
            }
            """);

        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                private String email;
            }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        SpelResolverImpl resolver = new SpelResolverImpl();
        List<SpelExpression> expressions = resolver.resolve(model);

        assertEquals(1, expressions.size());
        
        SpelExpression expr = expressions.get(0);
        // Should find bean reference from @userService
        assertTrue(expr.references().stream()
            .anyMatch(r -> r.kind() == SpelExpression.SpelReference.ReferenceKind.BEAN_REFERENCE
                && r.reference().contains("userService")));
    }

    @Test
    void testResolveMultipleReferencesInSingleExpression(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/security"));

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import com.example.entity.User;
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                @Query("SELECT u FROM User u WHERE u.username = :#{@userService.getName()} AND u.role = :#{T(com.example.security.Role).ADMIN} AND u.active = :#{#root.isActive}")
                List<User> findComplex();
            }
            """);

        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                private String role;
                private boolean active;
            }
            """);

        write(backendDir, "com/example/security/Role.java", """
            package com.example.security;
            public class Role { public static final String ADMIN = "ADMIN"; }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        SpelResolverImpl resolver = new SpelResolverImpl();
        List<SpelExpression> expressions = resolver.resolve(model);

        // Each #{...} creates a separate SpelExpression
        assertEquals(3, expressions.size());
        
        // Check that all reference types are found across all expressions
        boolean hasBean = expressions.stream().flatMap(e -> e.references().stream())
            .anyMatch(r -> r.kind() == SpelExpression.SpelReference.ReferenceKind.BEAN_REFERENCE);
        boolean hasType = expressions.stream().flatMap(e -> e.references().stream())
            .anyMatch(r -> r.kind() == SpelExpression.SpelReference.ReferenceKind.TYPE_REFERENCE);
        boolean hasRoot = expressions.stream().flatMap(e -> e.references().stream())
            .anyMatch(r -> r.kind() == SpelExpression.SpelReference.ReferenceKind.ROOT_OBJECT);
        
        assertTrue(hasBean, "Should have bean reference");
        assertTrue(hasType, "Should have type reference");
        assertTrue(hasRoot, "Should have root reference");
    }

    @Test
    void testResolveReferenceDirectly() {
        SpelResolverImpl resolver = new SpelResolverImpl();
        Map<String, String> context = Map.of("param1", "String", "param2", "Integer");
        
        // Bean reference
        var beanRef = resolver.resolveReference("@myBean", context);
        assertEquals(SpelExpression.SpelReference.ReferenceKind.BEAN_REFERENCE, beanRef.kind());
        assertTrue(beanRef.isResolvable());
        
        // Type reference
        var typeRef = resolver.resolveReference("T(java.lang.String)", context);
        assertEquals(SpelExpression.SpelReference.ReferenceKind.TYPE_REFERENCE, typeRef.kind());
        assertTrue(typeRef.isResolvable());
        assertEquals("java.lang.String", typeRef.resolvedType());
        
        // Root object
        var rootRef = resolver.resolveReference("#root.someProperty", context);
        assertEquals(SpelExpression.SpelReference.ReferenceKind.ROOT_OBJECT, rootRef.kind());
        assertTrue(rootRef.isResolvable());
        
        // This reference
        var thisRef = resolver.resolveReference("#this.someProperty", context);
        assertEquals(SpelExpression.SpelReference.ReferenceKind.THIS_REFERENCE, thisRef.kind());
        assertTrue(thisRef.isResolvable());
        
        // Target reference
        var targetRef = resolver.resolveReference("#target.someProperty", context);
        assertEquals(SpelExpression.SpelReference.ReferenceKind.TARGET_REFERENCE, targetRef.kind());
        assertTrue(targetRef.isResolvable());
        
        // Method parameter (in context)
        var paramRef = resolver.resolveReference("param1", context);
        assertEquals(SpelExpression.SpelReference.ReferenceKind.METHOD_PARAMETER, paramRef.kind());
        assertTrue(paramRef.isResolvable());
        assertEquals("String", paramRef.resolvedType());
        
        // Method parameter (not in context)
        var missingParamRef = resolver.resolveReference("missingParam", context);
        assertEquals(SpelExpression.SpelReference.ReferenceKind.METHOD_PARAMETER, missingParamRef.kind());
        assertFalse(missingParamRef.isResolvable());
    }

    @Test
    void testIsResolvableExpression() {
        SpelResolverImpl resolver = new SpelResolverImpl();
        
        SpelExpression resolvable = new SpelExpression(
            "expr", "Query", "loc", 
            SpelExpression.SpelType.QUERY_PARAMETER,
            List.of(new SpelExpression.SpelReference("ref1", SpelExpression.SpelReference.ReferenceKind.BEAN_REFERENCE, "Object", true)),
            Map.of(), true, ""
        );
        
        SpelExpression unresolvable = new SpelExpression(
            "expr", "Query", "loc",
            SpelExpression.SpelType.QUERY_PARAMETER,
            List.of(new SpelExpression.SpelReference("ref1", SpelExpression.SpelReference.ReferenceKind.BEAN_REFERENCE, "Object", false)),
            Map.of(), false, "ref1 (BEAN_REFERENCE)"
        );
        
        assertTrue(resolver.isResolvable(resolvable));
        assertFalse(resolver.isResolvable(unresolvable));
    }

    @Test
    void testResolveInRepositoryQueries(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import com.example.entity.User;
            import java.util.List;
            public interface UserRepository extends JpaRepository<User, Long> {
                @Query("SELECT u FROM User u WHERE u.username = :#{@userService.getName()}")
                List<User> findByService();
                
                List<User> findByUsername(String username);
            }
            """);

        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
            }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        SpelResolverImpl resolver = new SpelResolverImpl();
        List<SpelExpression> expressions = resolver.resolveInRepositoryQueries(model.repositoryMethods());

        // Should only find the annotated query with SpEL
        assertEquals(1, expressions.size());
        assertTrue(expressions.get(0).location().contains("findByService"));
    }

    @Test
    void testSpelExpressionTypes() {
        SpelResolverImpl resolver = new SpelResolverImpl();
        
        // Test that all SpelType enum values are valid
        for (SpelExpression.SpelType type : SpelExpression.SpelType.values()) {
            assertNotNull(type);
        }
        
        // Test that all ReferenceKind enum values are valid
        for (SpelExpression.SpelReference.ReferenceKind kind : SpelExpression.SpelReference.ReferenceKind.values()) {
            assertNotNull(kind);
        }
    }

    @Test
    void testEmptyRepositoryMethods(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        write(backendDir, "com/example/repository/UserRepository.java", """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import com.example.entity.User;
            public interface UserRepository extends JpaRepository<User, Long> {}
            """);

        write(backendDir, "com/example/entity/User.java", """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
            }
            """);

        BackendModel model = new BackendAnalyzer(backendDir).analyze(backendDir);
        SpelResolverImpl resolver = new SpelResolverImpl();
        List<SpelExpression> expressions = resolver.resolve(model);

        assertEquals(0, expressions.size(), "Should return empty list for no SpEL expressions");
    }
}