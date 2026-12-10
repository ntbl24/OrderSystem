package com.abug.order.infrastructure.persistence;

import com.abug.order.infrastructure.persistence.entity.CheckoutQuarantineEntity;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CheckoutQuarantine {
    private final EntityManager em;
    private final Clock clock;
    @Transactional
    public void retain(String topic,int partition,long offset,String body,String reason) {
        Long count=em.createQuery("select count(q) from CheckoutQuarantineEntity q where q.topic=:t and q.partition=:p and q.offset=:o",Long.class)
                .setParameter("t",topic).setParameter("p",partition).setParameter("o",offset).getSingleResult();
        if(count>0)
            return;
        CheckoutQuarantineEntity e= new CheckoutQuarantineEntity(
                UUID.randomUUID(),
                topic,
                partition,
                offset,
                body==null?null:body.substring(0,Math.min(body.length(),262144)),
                clock.instant(),
                reason
        );
        em.persist(e);
    }
}
