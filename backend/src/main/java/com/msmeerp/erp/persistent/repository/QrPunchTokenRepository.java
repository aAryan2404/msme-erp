package com.msmeerp.erp.persistent.repository;

import com.msmeerp.erp.persistent.entity.QrPunchToken;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QrPunchTokenRepository extends JpaRepository<QrPunchToken, UUID> {

    Optional<QrPunchToken> findByToken(String token);
}
