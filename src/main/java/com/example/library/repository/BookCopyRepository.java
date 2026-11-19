package com.example.library.repository;

import com.example.library.entity.BookCopy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface BookCopyRepository extends JpaRepository<BookCopy, String> {

    @Query("select c from BookCopy c where c.book.id = :bookId order by c.createTime asc, c.id asc")
    List<BookCopy> findAllByBookId(@Param("bookId") String bookId);

    @Query("select c from BookCopy c where c.book.id = :bookId and c.isBorrowed = false order by c.createTime asc, c.id asc")
    List<BookCopy> findAvailableByBookId(@Param("bookId") String bookId);

    @Query("select count(c) from BookCopy c where c.book.id = :bookId")
    long countByBookId(@Param("bookId") String bookId);

    @Query("select count(c) from BookCopy c where c.book.id = :bookId and c.isBorrowed = true")
    long countBorrowedByBookId(@Param("bookId") String bookId);

    @Query("select count(c) from BookCopy c where c.book.id = :bookId and c.isBorrowed = false")
    long countAvailableByBookId(@Param("bookId") String bookId);

    /** 批量统计：图书 id -> [副本总数, 已借出数] */
    @Query("select c.book.id, count(c), "
            + "sum(case when c.isBorrowed = true then 1 else 0 end) "
            + "from BookCopy c where c.book.id in :bookIds group by c.book.id")
    List<Object[]> countGroupByBookIds(@Param("bookIds") Collection<String> bookIds);
}