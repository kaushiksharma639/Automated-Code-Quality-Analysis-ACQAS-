package ACQAS.demo.service;

import ACQAS.demo.dto.AuthDtos.AuthResponse;
import ACQAS.demo.dto.AuthDtos.LoginRequest;
import ACQAS.demo.dto.AuthDtos.RegisterRequest;
import ACQAS.demo.dto.AuthDtos.UserSummary;
import ACQAS.demo.entity.User;
import ACQAS.demo.entity.UserSession;
import ACQAS.demo.repository.UserRepository;
import ACQAS.demo.repository.UserSessionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Optional;

@Service
public class AuthService {

	private static final long SESSION_DAYS = 14;
	private final UserRepository userRepository;
	private final UserSessionRepository sessionRepository;
	private final PasswordEncoder passwordEncoder;
	private final SecureRandom secureRandom = new SecureRandom();

	public AuthService(
			UserRepository userRepository,
			UserSessionRepository sessionRepository,
			PasswordEncoder passwordEncoder
	) {
		this.userRepository = userRepository;
		this.sessionRepository = sessionRepository;
		this.passwordEncoder = passwordEncoder;
	}

	@Transactional
	public AuthResponse register(RegisterRequest request) {
		String username = request.username().trim();
		String email = request.email().trim().toLowerCase();

		if (userRepository.existsByUsernameIgnoreCase(username)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Username is already taken");
		}
		if (userRepository.existsByEmailIgnoreCase(email)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already registered");
		}

		User user = new User();
		user.setUsername(username);
		user.setEmail(email);
		user.setPasswordHash(passwordEncoder.encode(request.password()));
		user = userRepository.save(user);

		return createSessionResponse(user);
	}

	@Transactional
	public AuthResponse login(LoginRequest request) {
		String identifier = request.usernameOrEmail().trim();
		User user = userRepository.findByUsernameIgnoreCase(identifier)
				.or(() -> userRepository.findByEmailIgnoreCase(identifier.toLowerCase()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username/email or password"));

		if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username/email or password");
		}

		return createSessionResponse(user);
	}

	@Transactional(readOnly = true)
	public Optional<User> resolveSessionUser(String token) {
		if (token == null || token.isBlank()) {
			return Optional.empty();
		}
		return sessionRepository.findByTokenAndExpiresAtAfter(token.trim(), Instant.now())
				.map(UserSession::getUser);
	}

	@Transactional
	public void logout(String token) {
		if (token != null && !token.isBlank()) {
			sessionRepository.deleteByToken(token.trim());
		}
	}

	public UserSummary toSummary(User user) {
		return new UserSummary(user.getId(), user.getUsername(), user.getEmail());
	}

	private AuthResponse createSessionResponse(User user) {
		byte[] bytes = new byte[48];
		secureRandom.nextBytes(bytes);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

		UserSession session = new UserSession();
		session.setToken(token);
		session.setUser(user);
		session.setExpiresAt(Instant.now().plus(SESSION_DAYS, ChronoUnit.DAYS));
		sessionRepository.save(session);

		return new AuthResponse(token, toSummary(user));
	}
}
