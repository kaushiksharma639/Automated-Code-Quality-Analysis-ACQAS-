package ACQAS.demo.controller;

import ACQAS.demo.dto.AuthDtos.AuthResponse;
import ACQAS.demo.dto.AuthDtos.LoginRequest;
import ACQAS.demo.dto.AuthDtos.RegisterRequest;
import ACQAS.demo.dto.AuthDtos.UserSummary;
import ACQAS.demo.entity.User;
import ACQAS.demo.security.TokenAuthFilter;
import ACQAS.demo.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	public AuthResponse register(@Valid @RequestBody RegisterRequest request) {
		return authService.register(request);
	}

	@PostMapping("/login")
	public AuthResponse login(@Valid @RequestBody LoginRequest request) {
		return authService.login(request);
	}

	@PostMapping("/logout")
	public Map<String, String> logout(HttpServletRequest request) {
		String token = TokenAuthFilter.extractToken(request);
		authService.logout(token);
		return Map.of("status", "logged_out");
	}

	@GetMapping("/me")
	public UserSummary me(@AuthenticationPrincipal User user) {
		return authService.toSummary(user);
	}
}
