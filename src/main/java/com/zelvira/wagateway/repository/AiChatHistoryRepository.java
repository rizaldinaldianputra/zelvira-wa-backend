package com.zelvira.wagateway.repository;

import com.zelvira.wagateway.entity.AiChatHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiChatHistoryRepository extends JpaRepository<AiChatHistory, Long> {
    List<AiChatHistory> findTop10BySessionIdAndSenderNumberOrderByCreatedAtDesc(String sessionId, String senderNumber);

    void deleteBySessionIdAndSenderNumber(String sessionId, String senderNumber);
}
