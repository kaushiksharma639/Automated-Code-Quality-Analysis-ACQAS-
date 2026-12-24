package ACQAS.demo;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AcqasIntegrationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Test
	void unauthenticatedAccessIsRejected() throws Exception {
		mockMvc.perform(get("/api/analyses"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void registerAnalyzeUploadCompareAndIsolateHistory() throws Exception {
		String tokenA = registerUser("alice", "alice@example.com", "secret123");
		String tokenB = registerUser("bob", "bob@example.com", "secret123");

		String buggyPython = """
				import os
				API_KEY = "sk-live-hardcoded-12345"
				def get_user(cursor, user_id):
				    query = f"SELECT * FROM users WHERE id = {user_id}"
				    try:
				        cursor.execute(query)
				    except:
				        pass
				    print("debug user")
				""";

		String analyzePayload = objectMapper.writeValueAsString(java.util.Map.of(
				"title", "UserQuery.py",
				"filename", "UserQuery.py",
				"code", buggyPython
		));

		MvcResult firstRes = mockMvc.perform(post("/api/analyses")
						.header("Authorization", "Bearer " + tokenA)
						.contentType(MediaType.APPLICATION_JSON)
						.content(analyzePayload))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.detectedLanguage").value("Python"))
				.andExpect(jsonPath("$.status").value("FAIL"))
				.andExpect(jsonPath("$.breakdown.security").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)))
				.andExpect(jsonPath("$.issues[0].severity").value("CRITICAL"))
				.andReturn();

		JsonNode firstJson = objectMapper.readTree(firstRes.getResponse().getContentAsString());
		long firstId = firstJson.get("id").asLong();
		assertThat(firstJson.get("issues").isArray()).isTrue();
		assertThat(firstJson.get("issues").get(0).get("lineNumber").asInt()).isPositive();
		assertThat(firstJson.get("issues").get(0).get("explanation").asString()).isNotBlank();
		assertThat(firstJson.get("issues").get(0).get("suggestedFix").asString()).isNotBlank();

		// Upload cleaner fixed version via multipart upload
		String cleanerPython = """
				import os

				def get_user(cursor, user_id):
				    query = "SELECT * FROM users WHERE id = %s"
				    cursor.execute(query, (user_id,))
				""";
		MockMultipartFile file = new MockMultipartFile(
				"file",
				"UserQuery.py",
				"text/plain",
				cleanerPython.getBytes()
		);

		MvcResult secondRes = mockMvc.perform(multipart("/api/analyses/upload")
						.file(file)
						.header("Authorization", "Bearer " + tokenA))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.detectedLanguage").value("Python"))
				.andExpect(jsonPath("$.status").value("PASS"))
				.andExpect(jsonPath("$.score").value(100))
				.andReturn();

		long secondId = objectMapper.readTree(secondRes.getResponse().getContentAsString()).get("id").asLong();

		// History lists both analyses for Alice
		mockMvc.perform(get("/api/analyses")
						.header("Authorization", "Bearer " + tokenA))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2));

		// Compare baseline vs improved run
		mockMvc.perform(get("/api/analyses/compare")
						.param("baselineId", String.valueOf(firstId))
						.param("currentId", String.valueOf(secondId))
						.header("Authorization", "Bearer " + tokenA))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.scoreDelta").value(org.hamcrest.Matchers.greaterThan(0)))
				.andExpect(jsonPath("$.resolvedIssues.length()").value(org.hamcrest.Matchers.greaterThan(0)));

		// Private account isolation: Bob cannot see or delete Alice's analysis
		mockMvc.perform(get("/api/analyses")
						.header("Authorization", "Bearer " + tokenB))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(0));

		mockMvc.perform(get("/api/analyses/" + firstId)
						.header("Authorization", "Bearer " + tokenB))
				.andExpect(status().isNotFound());

		mockMvc.perform(delete("/api/analyses/" + firstId)
						.header("Authorization", "Bearer " + tokenB))
				.andExpect(status().isNotFound());
	}

	@Test
	void brokenJavaAndPythonSyntaxErrorsAreCaught() throws Exception {
		String token = registerUser("charlie", "charlie@example.com", "secret123");

		String missingSemicolonJava = """
				public static boolean isPalindrome(String str) {
				    str = str.toLowerCase();
				    int left = 0, right = str.length() - 1
				    while (left < right) {
				        if (str.charAt(left++) != str.charAt(right--)) return false;
				    }
				    return true;
				}
				""";

		String payload1 = objectMapper.writeValueAsString(java.util.Map.of(
				"code", missingSemicolonJava
		));

		mockMvc.perform(post("/api/analyses")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(payload1))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.detectedLanguage").value("Java"))
				.andExpect(jsonPath("$.status").value("FAIL"))
				.andExpect(jsonPath("$.score").value(org.hamcrest.Matchers.lessThanOrEqualTo(45)))
				.andExpect(jsonPath("$.issues[0].severity").value("CRITICAL"))
				.andExpect(jsonPath("$.issues[0].lineNumber").value(3));

		String missingBraceJava = """
				public static boolean isPalindrome(String str)
				    str = str.toLowerCase()
				    int left = 0, right = str.length() - 1;
				    while (left < right) {
				        if (str.charAt(left++) != str.charAt(right--)) return false;
				    }
				    return true;
				}
				""";

		String payload2 = objectMapper.writeValueAsString(java.util.Map.of(
				"code", missingBraceJava
		));

		mockMvc.perform(post("/api/analyses")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(payload2))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.detectedLanguage").value("Java"))
				.andExpect(jsonPath("$.status").value("FAIL"))
				.andExpect(jsonPath("$.totalIssues").value(org.hamcrest.Matchers.greaterThanOrEqualTo(3)));
	}

	private String registerUser(String username, String email, String password) throws Exception {
		String body = objectMapper.writeValueAsString(java.util.Map.of(
				"username", username,
				"email", email,
				"password", password
		));
		MvcResult result = mockMvc.perform(post("/api/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andReturn();
		return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asString();
	}
}
