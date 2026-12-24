package ACQAS.demo.entity;

public enum IssueCategory {
	BUGS,
	SECURITY,
	DESIGN,
	STYLE;

	public static IssueCategory fromString(String value) {
		if (value == null) {
			return BUGS;
		}
		return switch (value.trim().toUpperCase()) {
			case "SECURITY", "VULNERABILITY" -> SECURITY;
			case "DESIGN", "ARCHITECTURE", "MAINTAINABILITY", "PERFORMANCE" -> DESIGN;
			case "STYLE", "FORMATTING", "LINT", "CONVENTION" -> STYLE;
			default -> BUGS;
		};
	}
}
