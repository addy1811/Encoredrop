package com.encoredrop.inventory.repository;
 
import com.encoredrop.inventory.entity.Event;
import org.springframework.data.jpa.repository.JpaRepository;
 
import java.util.UUID;
 
public interface EventRepository extends JpaRepository<Event, UUID> {
}
 