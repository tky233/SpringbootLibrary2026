package com.example.library.repository;

import com.example.library.entity.AiChatLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiChatLogRepository extends JpaRepository<AiChatLog, String> {

    List<AiChatLog> findTop20BySessionIdOrderByCreateTimeAsc(String sessionId);

    Page<AiChatLog> findAllByOrderByCreateTimeDesc(Pageable pageable);

    long countByGrounded(Boolean grounded);

    long countByUsedAi(Boolean usedAi);

    long countByFeedback(String feedback);

    @Query("select coalesce(avg(l.topScore), 0) from AiChatLog l where l.grounded = true")
    double averageTopScore();
}