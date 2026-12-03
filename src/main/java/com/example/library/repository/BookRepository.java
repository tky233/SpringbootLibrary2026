package com.example.library.repository;

import com.example.library.entity.Book;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BookRepository extends JpaRepository<Book, String>, JpaSpecificationExecutor<Book> {

    boolean existsByTitle(String title);

    Optional<Book> findFirstByTitle(String title);

    long countByStatusNot(String status);

    long countByStatusNotAndStockGreaterThan(String status, Integer stock);

    long countByStatus(String status);

    @Query("select coalesce(sum(b.stock), 0) from Book b where b.status <> '已废弃'")
    long sumAvailableStock();

    @Query("select distinct b.type from Book b where b.type is not null and b.type <> '' order by b.type")
    List<String> findDistinctTypes();

    @Query("select b.status, count(b) from Book b group by b.status")
    List<Object[]> countGroupByStatus();

    /** 全部作者（自然语言查询时用于识别「某某的书」） */
    @Query("select distinct b.author from Book b where b.author is not null and b.author <> '' order by b.author")
    List<String> findDistinctAuthors();

    /** 未废弃的全部图书（语义检索候选集） */
    List<Book> findByStatusNot(String status);

    /** 按类型查询未废弃图书 */
    List<Book> findByTypeAndStatusNot(String type, String status);
}