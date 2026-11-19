package com.example.library.repository;

import com.example.library.entity.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface AttachmentRepository extends JpaRepository<Attachment, String> {

    List<Attachment> findByBizTypeAndBizIdOrderByImageTypeDescSortNoAsc(String bizType, String bizId);

    List<Attachment> findByBizTypeAndBizIdInAndImageTypeOrderBySortNoAsc(
            String bizType, Collection<String> bizIds, String imageType);

    List<Attachment> findByBizTypeAndBizIdIn(String bizType, Collection<String> bizIds);

    Optional<Attachment> findFirstByBizTypeAndBizIdAndImageType(String bizType, String bizId, String imageType);

    long countByBizTypeAndBizId(String bizType, String bizId);

    List<Attachment> findByBizTypeAndBizId(String bizType, String bizId);
}