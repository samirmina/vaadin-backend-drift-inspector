package com.backendmcp.dataflow;

import com.backendmcp.backend.BackendAnalyzer;
import com.backendmcp.backend.BackendModel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class RepositoryQueryDeriverTest {

    @Test
    void testDeriveQueryFromFindByMethod(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        Files.writeString(backendDir.resolve("com/example/repository/UserRepository.java"), """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import com.example.entity.User;
            import java.util.List;
            import java.util.Optional;
            public interface UserRepository extends JpaRepository<User, Long> {
                Optional<User> findByUsername(String username);
                List<User> findByEmailAndActive(String email, boolean active);
                User findFirstByOrderByCreatedAtDesc();
                long countByActiveTrue();
            }
            """);

        Files.writeString(backendDir.resolve("com/example/entity/User.java"), """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class User {
                @Id @GeneratedValue private Long id;
                private String username;
                private String email;
                private boolean active;
                private java.time.LocalDateTime createdAt;
            }
            """);

        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendDir);
        BackendModel model = backendAnalyzer.analyze(backendDir);
        RepositoryQueryDeriver deriver = new RepositoryQueryDeriverImpl();
        List<RepositoryQuery> queries = deriver.derive(model);

        assertEquals(4, queries.size());
        
        // findByUsername
        var q1 = queries.stream().filter(q -> q.methodName().equals("findByUsername")).findFirst().orElseThrow();
        assertEquals(RepositoryQuery.QueryOrigin.DERIVED_METHOD_NAME, q1.origin());
        assertTrue(q1.getEffectiveQuery().isPresent());
        assertTrue(q1.getEffectiveQuery().get().contains("username"));
        assertEquals(1, q1.parameters().size());
        assertEquals("username", q1.parameters().get(0));
        
        // findByEmailAndActive
        var q2 = queries.stream().filter(q -> q.methodName().equals("findByEmailAndActive")).findFirst().orElseThrow();
        assertEquals(RepositoryQuery.QueryOrigin.DERIVED_METHOD_NAME, q2.origin());
        assertEquals(2, q2.parameters().size());
        
        // findFirstByOrderByCreatedAtDesc
        var q3 = queries.stream().filter(q -> q.methodName().equals("findFirstByOrderByCreatedAtDesc")).findFirst().orElseThrow();
        assertEquals(RepositoryQuery.QueryOrigin.DERIVED_METHOD_NAME, q3.origin());
        assertEquals(0, q3.parameters().size());
        
        // countByActiveTrue
        var q4 = queries.stream().filter(q -> q.methodName().equals("countByActiveTrue")).findFirst().orElseThrow();
        assertEquals(RepositoryQuery.QueryOrigin.DERIVED_METHOD_NAME, q4.origin());
        assertEquals(0, q4.parameters().size());
    }

    @Test
    void testDeriveQueryFromAnnotatedQuery(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        Files.writeString(backendDir.resolve("com/example/repository/OrderRepository.java"), """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.Query;
            import com.example.entity.Order;
            import java.util.List;
            public interface OrderRepository extends JpaRepository<Order, Long> {
                @Query("SELECT o FROM Order o WHERE o.customerId = :customerId AND o.status = :status")
                List<Order> findByCustomerAndStatus(@Param("customerId") String customerId, @Param("status") String status);
                
                @Query(value = "SELECT * FROM orders WHERE total > ?1", nativeQuery = true)
                List<Order> findByTotalGreaterThan(double total);
                
                @Query("SELECT o FROM Order o WHERE o.createdAt > :#{T(java.time.LocalDateTime).now().minusDays(30)}")
                List<Order> findRecentOrders();
            }
            """);

        Files.writeString(backendDir.resolve("com/example/entity/Order.java"), """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class Order {
                @Id @GeneratedValue private Long id;
                private String customerId;
                private String status;
                private double total;
                private java.time.LocalDateTime createdAt;
            }
            """);

        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendDir);
        BackendModel model = backendAnalyzer.analyze(backendDir);
        RepositoryQueryDeriver deriver = new RepositoryQueryDeriverImpl();
        List<RepositoryQuery> queries = deriver.derive(model);

        assertEquals(3, queries.size());
        
        // JPQL query with named parameters
        var q1 = queries.stream().filter(q -> q.methodName().equals("findByCustomerAndStatus")).findFirst().orElseThrow();
        assertEquals(RepositoryQuery.QueryOrigin.ANNOTATED_QUERY, q1.origin());
        assertFalse(q1.isNative());
        assertEquals(2, q1.parameters().size());
        assertTrue(q1.getEffectiveQuery().get().contains("customerId"));
        assertTrue(q1.getEffectiveQuery().get().contains("status"));
        
        // Native query
        var q2 = queries.stream().filter(q -> q.methodName().equals("findByTotalGreaterThan")).findFirst().orElseThrow();
        assertEquals(RepositoryQuery.QueryOrigin.ANNOTATED_QUERY, q2.origin());
        assertTrue(q2.isNative());
        assertEquals(1, q2.parameters().size());
        
        // Query with SpEL
        var q3 = queries.stream().filter(q -> q.methodName().equals("findRecentOrders")).findFirst().orElseThrow();
        assertEquals(RepositoryQuery.QueryOrigin.ANNOTATED_QUERY, q3.origin());
        assertFalse(q3.isNative());
        assertTrue(q3.getEffectiveQuery().get().contains("minusDays"));
    }

    @Test
    void testDeriveQueryWithEntityGraph(@TempDir Path tempDir) throws Exception {
        Path backendDir = tempDir.resolve("backend");
        Files.createDirectories(backendDir.resolve("com/example/repository"));
        Files.createDirectories(backendDir.resolve("com/example/entity"));

        Files.writeString(backendDir.resolve("com/example/repository/ProductRepository.java"), """
            package com.example.repository;
            import org.springframework.data.jpa.repository.JpaRepository;
            import org.springframework.data.jpa.repository.EntityGraph;
            import com.example.entity.Product;
            import java.util.List;
            public interface ProductRepository extends JpaRepository<Product, Long> {
                @EntityGraph(attributePaths = {"category", "reviews"})
                List<Product> findByCategory(String category);
                
                @EntityGraph(attributePaths = "supplier")
                Optional<Product> findById(Long id);
            }
            """);

        Files.writeString(backendDir.resolve("com/example/entity/Product.java"), """
            package com.example.entity;
            import jakarta.persistence.*;
            import lombok.Data;
            @Entity @Data
            public class Product {
                @Id @GeneratedValue private Long id;
                private String name;
                private String category;
                @ManyToOne private Category category;
                @OneToMany private List<Review> reviews;
                @ManyToOne private Supplier supplier;
            }
            """);

        BackendAnalyzer backendAnalyzer = new BackendAnalyzer(backendDir);
        BackendModel model = backendAnalyzer.analyze(backendDir);
        RepositoryQueryDeriver deriver = new RepositoryQueryDeriverImpl();
        List<RepositoryQuery> queries = deriver.derive(model);

        assertEquals(2, queries.size());
        
        var q1 = queries.stream().filter(q -> q.methodName().equals("findByCategory")).findFirst().orElseThrow();
        assertEquals(RepositoryQuery.QueryOrigin.ENTITY_GRAPH, q1.origin());
        assertTrue(q1.hasEntityGraph());
        assertEquals(2, q1.entityGraphAttributes().size());
        assertTrue(q1.entityGraphAttributes().contains("category"));
        assertTrue(q1.entityGraphAttributes().contains("reviews"));
    }

    @Test
    void testExtractParametersFromMethodName() {
        RepositoryQueryDeriver deriver = new RepositoryQueryDeriverImpl();
        
        List<String> params1 = deriver.extractParametersFromMethodName("findByUsername");
        assertEquals(List.of("username"), params1);
        
        List<String> params2 = deriver.extractParametersFromMethodName("findByEmailAndActive");
        assertEquals(List.of("email", "active"), params2);
        
        List<String> params3 = deriver.extractParametersFromMethodName("findFirstByOrderByCreatedAtDesc");
        assertEquals(List.of(), params3);
        
        List<String> params4 = deriver.extractParametersFromMethodName("countByActiveTrue");
        assertEquals(List.of(), params4);
    }

    @Test
    void testExtractOrderByFromMethodName() {
        RepositoryQueryDeriver deriver = new RepositoryQueryDeriverImpl();
        
        var order1 = deriver.extractOrderByFromMethodName("findByOrderByCreatedAtDesc");
        assertTrue(order1.containsKey("createdAt"));
        assertEquals("DESC", order1.get("createdAt"));
        
        var order2 = deriver.extractOrderByFromMethodName("findByOrderByNameAsc");
        assertTrue(order2.containsKey("name"));
        assertEquals("ASC", order2.get("name"));
    }

    @Test
    void testExtractProjectionFromReturnType() {
        RepositoryQueryDeriver deriver = new RepositoryQueryDeriverImpl();
        
        Optional<String> proj1 = deriver.extractProjectionFromReturnType("com.example.projection.UserSummary");
        assertTrue(proj1.isPresent());
        assertEquals("UserSummary", proj1.get());
        
        Optional<String> proj2 = deriver.extractProjectionFromReturnType("java.util.List<com.example.entity.User>");
        assertFalse(proj2.isPresent());
    }
}