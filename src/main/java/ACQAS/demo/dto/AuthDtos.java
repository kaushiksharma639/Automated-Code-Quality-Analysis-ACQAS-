package ACQAS.demo.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

	private AuthDtos() {
	}

	public record RegisterRequest(
			@NotBlank(message = "Username is required")
			@Size(min = 3, max = 50, message = "Username must be 3 to 50 characters")
			String username,

			@NotBlank(message = "Email is required")
			@Email(message = "Please enter a valid email address")
			String email,

			@NotBlank(message = "Password is required")
			@Size(min = 6, max = 100, message = "Password must be at least 6 characters")
			String password
	) {
	}

	public record LoginRequest(
			@NotBlank(message = "Username or email is required")
			String usernameOrEmail,

			@NotBlank(message = "Password is required")
			String password
	) {
	}

	public record UserSummary(
			Long id,
			String username,
			String email
	) {
	}

	public record AuthResponse(
			String token,
			UserSummary user
	) {
	}
}
