package com.campusfind.repository;

import com.campusfind.entity.CustodyLog;
import com.campusfind.entity.FoundItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CustodyLogRepository extends JpaRepository<CustodyLog, Long> {
    List<CustodyLog> findByFoundItemOrderByChangedAtAsc(FoundItem foundItem);
}
