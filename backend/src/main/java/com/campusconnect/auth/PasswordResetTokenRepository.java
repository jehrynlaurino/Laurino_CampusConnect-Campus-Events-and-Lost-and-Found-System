package com.campusconnect.auth;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.Optional;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {
    @Query("select t.user.id from PasswordResetToken t where t.tokenHash = :hash")
    Optional<Long> findOwnerId(@Param("hash") String hash);

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    @Modifying(flushAutomatically = true)
    @Query("update PasswordResetToken token set token.usedAt = :usedAt where token.user.id = :userId and token.usedAt is null")
    int invalidateActiveByUserId(@Param("userId") Long userId, @Param("usedAt") Instant usedAt);

    @Modifying(flushAutomatically = true)
    @Query("update PasswordResetToken token set token.usedAt = :usedAt where token.id = :id and token.usedAt is null and token.expiresAt > :now")
    int consumeIfActive(@Param("id") Long id, @Param("now") Instant now, @Param("usedAt") Instant usedAt);
}
