package dev.vitu.vela.conversation;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MessageRepository extends JpaRepository<Message, Long> {

    boolean existsByExternalKey(String externalKey);

    List<Message> findByConversationIdOrderByIdAsc(Long conversationId);

    Optional<Message> findFirstByConversationIdAndHandledFalseOrderByIdAsc(Long conversationId);

    List<Message> findByConversationIdAndHandledFalse(Long conversationId);

    long countByConversationIdAndHandledFalse(Long conversationId);

    @Query("""
            select m from Message m
            where m.id in (select max(x.id) from Message x where x.conversationId in :conversations group by x.conversationId)
            """)
    List<Message> findLastOfEach(Collection<Long> conversations);
}
