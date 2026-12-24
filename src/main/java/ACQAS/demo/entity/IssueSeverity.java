package ACQAS.demo.entity;

public enum IssueSeverity {
	CRITICAL(4, 22),
	HIGH(3, 14),
	MEDIUM(2, 7),
	LOW(1, 3);

	private final int rank;
	private final int penalty;

	IssueSeverity(int rank, int penalty) {
		this.rank = rank;
		this.penalty = penalty;
	}

	public int getRank() {
		return rank;
	}

	public int getPenalty() {
		return penalty;
	}

	public static IssueSeverity fromString(String value) {
		if (value == null) {
			return MEDIUM;
		}
		return switch (value.trim().toUpperCase()) {
			case "CRITICAL", "BLOCKER" -> CRITICAL;
			case "HIGH", "ERROR", "MAJOR" -> HIGH;
			case "LOW", "INFO", "MINOR" -> LOW;
			default -> MEDIUM;
		};
	}
}
