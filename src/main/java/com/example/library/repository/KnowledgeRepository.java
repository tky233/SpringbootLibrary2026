package com.example.library.repository;

import com.example.library.entity.Knowledge;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface KnowledgeRepository extends JpaRepository<Knowledge, String> {

    Optional<Knowledge> findFirstByTitle(String title);

    List<Knowledge> findBySource(String source);

    long countBySource(String source);
}