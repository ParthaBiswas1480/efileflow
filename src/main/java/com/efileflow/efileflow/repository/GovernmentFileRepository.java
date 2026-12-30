package com.efileflow.efileflow.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.efileflow.efileflow.entity.GovernmentFile;
import com.efileflow.efileflow.enums.FileStatus;

public interface GovernmentFileRepository extends JpaRepository<GovernmentFile, Long> {

    @Query(value = "select nextval('file_tracking_seq')", nativeQuery = true)
    long nextTrackingNumber();

    @EntityGraph(attributePaths = {"createdBy", "assignedOfficer"})
    List<GovernmentFile> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"createdBy", "assignedOfficer"})
    List<GovernmentFile> findByCreatedByUsernameOrderByCreatedAtDesc(String username);

    @EntityGraph(attributePaths = {"createdBy", "assignedOfficer"})
    @Query("select f from GovernmentFile f left join f.assignedOfficer o "
            + "where f.status = :status or o.username = :username order by f.createdAt desc")
    List<GovernmentFile> findAvailableOrAssignedTo(@Param("status") FileStatus status,
                                                   @Param("username") String username);
}