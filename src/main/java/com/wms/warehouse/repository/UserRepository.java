package com.wms.warehouse.repository;

import com.wms.warehouse.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

public interface UserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByUsername(String username);

    @Transactional
    @Modifying
    @Query(value = """
            INSERT INTO users (username, password_hash, role)
            VALUES (:username, :passwordHash, :role)
            ON CONFLICT (username) DO NOTHING
            """, nativeQuery = true)
    void createIfMissing(@Param("username") String username,
                         @Param("passwordHash") String passwordHash,
                         @Param("role") String role);
}
