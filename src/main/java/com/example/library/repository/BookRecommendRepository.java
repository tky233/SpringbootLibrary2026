package com.example.library.repository;

import com.example.library.entity.BookRecommend;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface BookRecommendRepository extends JpaRepository<BookRecommend, String>,
        JpaSpecificationExecutor<BookRecommend> {
}