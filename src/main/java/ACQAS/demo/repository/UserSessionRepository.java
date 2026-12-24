package ACQAS.demo.repository;

import ACQAS.demo.entity.UserSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

public interface UserSessionRepository extends JpaRepository<UserSession, Long> {
	Optional<UserSession> findByTokenAndExpiresAtAfter(String token, Instant now);
	void deleteByToken(String token);
}
