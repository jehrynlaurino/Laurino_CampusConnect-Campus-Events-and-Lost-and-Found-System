package com.campusconnect.user;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmail(String email);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<AppUser> findLockedByEmail(String email);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    Optional<AppUser> findLockedById(Long id);

    java.util.List<AppUser> findAllByOrderByIdAsc(org.springframework.data.domain.Pageable page);

    boolean existsByEmail(String email);
}
