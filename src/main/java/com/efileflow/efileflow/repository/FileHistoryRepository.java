package com.efileflow.efileflow.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import com.efileflow.efileflow.entity.FileHistory;

public interface FileHistoryRepository extends Repository<FileHistory, Long> {

    FileHistory save(FileHistory history);

    @EntityGraph(attributePaths = "performedBy")
    List<FileHistory> findByFileIdOrderByCreatedAtAsc(Long fileId);
}