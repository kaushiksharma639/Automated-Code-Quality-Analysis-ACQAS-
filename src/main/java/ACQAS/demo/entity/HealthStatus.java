package ACQAS.demo.entity;

public enum HealthStatus {
	PASS,
	WARNING,
	FAIL;

	public static HealthStatus fromScore(int score) {
		if (score >= 80) {
			return PASS;
		}
		if (score >= 50) {
			return WARNING;
		}
		return FAIL;
	}
}
