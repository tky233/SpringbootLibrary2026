package com.example.library.repository;

import com.example.library.entity.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation, String>,
        JpaSpecificationExecutor<Reservation> {

    @Query("select r from Reservation r where r.book.id = :bookId and r.status = :status "
            + "order by r.createTime asc, r.id asc")
    List<Reservation> findByBookAndStatus(@Param("bookId") String bookId,
                                          @Param("status") String status);

    @Query("select count(r) from Reservation r where r.book.id = :bookId and r.status in :statuses")
    long countByBookAndStatuses(@Param("bookId") String bookId,
                                @Param("statuses") Collection<String> statuses);

    @Query("select count(r) from Reservation r where r.book.id = :bookId and r.status = :status")
    long countByBookAndStatus(@Param("bookId") String bookId, @Param("status") String status);

    /** 批量统计：图书 id -> 有效预约数 */
    @Query("select r.book.id, count(r) from Reservation r where r.book.id in :bookIds "
            + "and r.status in :statuses group by r.book.id")
    List<Object[]> countGroupByBookIds(@Param("bookIds") Collection<String> bookIds,
                                       @Param("statuses") Collection<String> statuses);

    @Query("select count(r) from Reservation r where r.status = :status")
    long countByStatus(@Param("status") String status);

    @Query("select count(r) from Reservation r where r.user.id = :userId and r.status in :statuses")
    long countByUserAndStatuses(@Param("userId") String userId,
                                @Param("statuses") Collection<String> statuses);

    @Query("select r from Reservation r where r.user.id = :userId and r.book.id = :bookId "
            + "and r.status in :statuses")
    List<Reservation> findActiveByUserAndBook(@Param("userId") String userId,
                                              @Param("bookId") String bookId,
                                              @Param("statuses") Collection<String> statuses);

    @Query("select r from Reservation r where r.user.id = :userId and r.book.id = :bookId "
            + "and r.status = '已通知' order by r.createTime asc")
    List<Reservation> findNotifiedByUserAndBook(@Param("userId") String userId,
                                                @Param("bookId") String bookId);
}