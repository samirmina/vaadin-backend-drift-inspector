package com.backendmcp.repository;

import com.backendmcp.model.DriftReportEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository for persisting and querying drift analysis reports.
 */
@Repository
public interface DriftReportRepository extends JpaRepository<DriftReportEntity, UUID> {

    List<DriftReportEntity> findByBackendRoot(String backendRoot);

    List<DriftReportEntity> findByVaadinRoot(String vaadinRoot);

    List<DriftReportEntity> findByBackendRootAndVaadinRoot(String backendRoot, String vaadinRoot);

    Optional<DriftReportEntity> findFirstByBackendRootAndVaadinRootOrderByCreatedAtDesc(
            String backendRoot, String vaadinRoot);

    long countByBackendRoot(String backendRoot);
}
