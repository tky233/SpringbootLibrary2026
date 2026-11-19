package com.example.library.repository;

import com.example.library.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, String> {

    @Query("select count(n) from Notification n where n.userId = :userId and n.isRead = false")
    long countUnread(@Param("userId") String userId);

    @Query("select n from Notification n where n.userId = :userId order by n.createTime desc")
    Page<Notification> pageByUser(@Param("userId") String userId, Pageable pageable);

    @Query("select n from Notification n where n.userId = :userId and n.isRead = false "
            + "order by n.createTime desc")
    Page<Notification> pageUnreadByUser(@Param("userId") String userId, Pageable pageable);

    @Query("select n from Notification n where n.userId = :userId order by n.createTime desc")
    List<Notification> latestByUser(@Param("userId") String userId, Pageable pageable);

    @Modifying
    @Query("update Notification n set n.isRead = true, n.updateTime = :now "
            + "where n.userId = :userId and n.isRead = false")
    int markAllRead(@Param("userId") String userId, @Param("now") java.time.LocalDateTime now);
}