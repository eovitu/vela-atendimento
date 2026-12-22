package dev.vitu.vela.conversation;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Conversation c where c.id = :id")
    Optional<Conversation> lock(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Conversation c where c.openKey = :openKey")
    Optional<Conversation> lockOpen(String openKey);

    Optional<Conversation> findFirstByChannelAndAddressOrderByIdDesc(String channel, String address);

    List<Conversation> findByStateInOrderByIdAsc(Collection<State> states);

    /** Work left behind by a restart. */
    @Query("""
            select c.id from Conversation c
            where c.summaryPending = true
               or exists (select 1 from Message m where m.conversationId = c.id and m.handled = false)
            """)
    List<Long> findUnfinished();
}
