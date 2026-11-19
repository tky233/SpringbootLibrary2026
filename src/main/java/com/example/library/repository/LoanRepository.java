package com.example.library.repository;

import com.example.library.entity.Loan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface LoanRepository extends JpaRepository<Loan, String>, JpaSpecificationExecutor<Loan> {

    @Query("select l from Loan l where l.user.id = :userId and l.bookCopy.id = :copyId and l.status = :status")
    Optional<Loan> findActiveLoan(@Param("userId") String userId,
                                  @Param("copyId") String copyId,
                                  @Param("status") String status);

    @Query("select count(l) from Loan l where l.status = :status")
    long countByStatus(@Param("status") String status);

    @Query("select count(l) from Loan l where l.status = '未还' and l.dueDate < :now")
    long countOverdue(@Param("now") LocalDateTime now);

    @Query("select count(l) from Loan l where l.user.id = :userId")
    long countByUserId(@Param("userId") String userId);

    @Query("select count(l) from Loan l where l.user.id = :userId and l.status = :status")
    long countByUserIdAndStatus(@Param("userId") String userId, @Param("status") String status);

    @Query("select count(l) from Loan l where l.user.id = :userId and l.status = '未还' and l.dueDate < :now")
    long countOverdueByUserId(@Param("userId") String userId, @Param("now") LocalDateTime now);

    @Query("select count(l) from Loan l where l.bookCopy.book.id = :bookId and l.status = '未还'")
    long countUnreturnedByBookId(@Param("bookId") String bookId);

    @Query("select count(l) from Loan l where l.bookCopy.id = :copyId")
    long countByCopyId(@Param("copyId") String copyId);

    @Query("select b.type as name, count(l) as total from Loan l join l.bookCopy c join c.book b "
            + "where b.type is not null and b.type <> '' group by b.type")
    List<Object[]> countGroupByBookType();

    @Query("select u.major as name, count(l) as total from Loan l join l.user u "
            + "where u.major is not null and u.major <> '' group by u.major")
    List<Object[]> countGroupByUserMajor();
}